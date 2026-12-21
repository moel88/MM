"""Splits a sound into its speech, its music and its effects (2.221.0, for Stone Free's beatdown, the user: "처음부터
노래가 나오고 목소리만 추출하지말고 타격음도 같이 추출했야함": the clip's music taken out, its voices and its blows kept).

usage: MSST=DIR python -I tools/stand/separate_dnr.py IN MODEL.chpt CONFIG.yaml OUT_DIR

The model is Bandit Plus (a band-split RNN by Karn Watcharasupat et al., trained on Divide and Remaster: speech, music
and effects), as github.com/ZFTurbo/Music-Source-Separation-Training gives it: DIR is a checkout of that repository
(its models/bandit code is used, nothing else of it: made with dfb586a1), MODEL and CONFIG its release v.1.0.3's
model_bandit_plus_dnr_sdr_11.47.chpt and config_dnr_bandit_bsrnn_multi_mus64.yaml. It needs PyTorch and torchaudio
(made with PyTorch 2.14.1 and torchaudio 2.11.1 for the CPU, conda-forge's: about five minutes for the 34.7 s clip on
four cores) and ffmpeg. The checkout's training code is not loaded: the libraries only it needs are stood in for here.

IN is anything ffmpeg reads; it is taken at 44.1 kHz in two channels (the model's), cut into overlapping pieces and put
back together as the repository's own inference does (each piece faded in and out over a tenth of it, the first and
the last not at the ends). OUT_DIR gets speech.wav, music.wav and effects.wav: 44.1 kHz, two channels, 32-bit float,
each as long as IN.
"""
import os
import subprocess
import sys
import types
from pathlib import Path

import numpy as np
import torch
import yaml

RATE = 44100
STEMS = ('speech', 'music', 'effects')


def decode(path):
    raw = subprocess.run(['ffmpeg', '-v', 'error', '-i', str(path), '-vn', '-ac', '2', '-ar', str(RATE), '-f', 'f32le', '-'],
                         check=True, capture_output=True).stdout
    return np.frombuffer(raw, dtype=np.float32).reshape(-1, 2).T.copy()


def write(x, path):
    subprocess.run(['ffmpeg', '-v', 'error', '-y', '-f', 'f32le', '-ar', str(RATE), '-ac', '2', '-i', '-', '-c:a', 'pcm_f32le', str(path)],
                   input=np.ascontiguousarray(x.T, dtype=np.float32).tobytes(), check=True)


def model_class(msst):
    """The checkout's MultiMaskMultiSourceBandSplitRNNSimple, its training code left out (its packages' own inits import it)."""
    root = Path(msst) / 'models'
    for name, path in (('models', root), ('models.bandit', root / 'bandit'), ('models.bandit.core', root / 'bandit/core')):
        m = types.ModuleType(name)
        m.__path__ = [str(path)]
        sys.modules[name] = m
    # what the model's own files import and do not use for it: its trainer's base class, the other band layouts' scales
    lightning = types.ModuleType('pytorch_lightning')
    lightning.LightningModule = torch.nn.Module
    sys.modules['pytorch_lightning'] = lightning
    librosa = types.ModuleType('librosa')
    librosa.hz_to_midi = lambda f: 12 * (np.log2(np.asanyarray(f)) - np.log2(440.0)) + 69
    librosa.midi_to_hz = lambda n: 440.0 * 2.0 ** ((np.asanyarray(n) - 69) / 12.0)
    sys.modules['librosa'] = librosa
    for name in ('spafe', 'spafe.fbanks', 'spafe.utils', 'spafe.utils.converters'):
        sys.modules[name] = types.ModuleType(name)
    sys.modules['spafe.fbanks'].bark_fbanks = None
    for f in ('erb2hz', 'hz2bark', 'hz2erb'):
        setattr(sys.modules['spafe.utils.converters'], f, None)
    from models.bandit.core.model import MultiMaskMultiSourceBandSplitRNNSimple
    return MultiMaskMultiSourceBandSplitRNNSimple


def windowing(size, fade):
    w = torch.ones(size)
    w[:fade] = torch.linspace(0, 1, fade)
    w[-fade:] = torch.linspace(1, 0, fade)
    return w


def demix(model, mix, chunk, overlap):
    """The repository's demix (utils/model_utils.py), on the CPU: (stems, 2, length)."""
    x = torch.tensor(mix, dtype=torch.float32)
    fade = chunk // 10
    step = chunk // overlap
    border = chunk - step
    length = x.shape[-1]
    padded = length > 2 * border and border > 0
    if padded:
        x = torch.nn.functional.pad(x, (border, border), mode='reflect')
    window = windowing(chunk, fade)
    result = torch.zeros((len(STEMS),) + tuple(x.shape))
    counter = torch.zeros(x.shape[-1])
    i = 0
    with torch.no_grad():
        while i < x.shape[1]:
            part = x[:, i:i + chunk]
            n = part.shape[-1]
            part = torch.nn.functional.pad(part, (0, chunk - n), mode='reflect' if n > chunk // 2 else 'constant')
            y = model(part[None])[0]
            w = window.clone()
            if i == 0:
                w[:fade] = 1
            if i + step >= x.shape[1]:
                w[-fade:] = 1
            result[..., i:i + n] += y[..., :n] * w[:n]
            counter[i:i + n] += w[:n]
            i += step
    result /= counter.clamp(min=1e-8)
    if padded:
        result = result[..., border:-border]
    return result.numpy()


def main():
    if len(sys.argv) != 5 or not os.environ.get('MSST'):
        sys.exit(__doc__)
    src, model_path, config_path, out = sys.argv[1:]
    config = yaml.safe_load(Path(config_path).read_text())
    assert tuple(config['model']['stems']) == STEMS, config['model']['stems']
    model = model_class(os.environ['MSST'])(**config['model'])
    state = torch.load(model_path, map_location='cpu', weights_only=True)
    if isinstance(state, dict) and 'state_dict' in state:
        state = state['state_dict']
    model.load_state_dict(state)
    model.eval()
    mix = decode(src)
    stems = demix(model, mix, config['audio']['chunk_size'], config['inference']['num_overlap'])
    out = Path(out)
    out.mkdir(parents=True, exist_ok=True)
    for name, s in zip(STEMS, stems):
        write(s, out / f'{name}.wav')
    left = mix - stems.sum(axis=0)
    print(f'{src}: {mix.shape[1] / RATE:.2f} s; ' + ', '.join(f'{n} {10 * np.log10(np.mean(s ** 2) + 1e-12):.1f} dB' for n, s in zip(STEMS, stems))
          + f'; the mix less the three {10 * np.log10(np.mean(left ** 2) + 1e-12):.1f} dB (the mix {10 * np.log10(np.mean(mix ** 2) + 1e-12):.1f} dB)')


if __name__ == '__main__':
    main()
