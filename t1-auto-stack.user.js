// ==UserScript==
// @name         T1 사옥 쌓기 자동 플레이
// @namespace    t1-auto-stack
// @version      2.0
// @description  움직이는 층이 아래층과 겹치는 순간 스페이스바를 대신 눌러 줍니다. 자동으로 쌓은 판은 서버로 보내지 않습니다.
// @match        https://d1gc1bnn2pl98e.cloudfront.net/*
// @grant        none
// @run-at       document-start
// ==/UserScript==

// 사용법 (PC 크롬/엣지)
//  1. https://d1gc1bnn2pl98e.cloudfront.net/ 를 연다
//  2. F12 → Console 탭에 이 파일 내용을 전부 붙여넣고 Enter
//     (붙여넣기가 막히면 콘솔에 allow pasting 을 직접 입력하고 Enter 한 뒤 다시 붙여넣기)
//  3. 게임에서 '시작하기'를 누르면 알아서 쌓는다. 왼쪽 아래 버튼으로 켜기/끄기
//  Tampermonkey를 쓰면 새 스크립트로 저장해 두고 매번 붙여넣지 않아도 된다.

(() => {
  'use strict';
  if (window.__t1auto) { window.__t1auto(); return; } // 다시 붙여넣으면 켜기/끄기

  // 게임 화면 기준 크기(540x760)와 규칙
  const VIEW_W = 540, VIEW_H = 760, FLOOR_H = 26;
  const PERFECT = 4.8; // 이만큼 어긋나도 PERFECT (줄었던 폭 +4)
  const GOOD = 10;     // 이만큼 어긋나도 GOOD (안 잘림)
  const SETTLE = 300;  // 층을 놓은 뒤 화면 흔들림과 카메라 이동이 끝나는 시간(ms)

  let on = true, assisted = false, gl = null, buf = new Uint8Array(0);
  let since = 0, seen = -1e9, last = null, steady = 0;

  // 한 층 높이의 띠에서 층이 차지하는 [왼쪽, 오른쪽]을 찾는다 (화면 중앙이 0인 게임 단위).
  // level: 바닥(T1 간판) = 0, 그 위 1층 = 1, ... 5층부터는 카메라가 따라 올라가 항상 같은 높이에 보인다.
  const findFloor = (level) => {
    const W = gl.drawingBufferWidth, H = gl.drawingBufferHeight, s = Math.min(W / VIEW_W, H / VIEW_H);
    const top = H / 2 + (240 - FLOOR_H * level) * s;
    const y0 = Math.ceil(top - 0.01), y1 = Math.floor(top + (level ? FLOOR_H : 8) * s + 0.01); // 바닥 층은 응원단에 가려지지 않는 윗부분만
    const w = Math.min(W, Math.round(552 * s)), x0 = Math.floor((W - w) / 2), h = y1 - y0;
    if (h < 2) return null;
    if (buf.length < w * h * 4) buf = new Uint8Array(w * h * 4);
    gl.readPixels(x0, H - y1, w, h, gl.RGBA, gl.UNSIGNED_BYTE, buf);

    // 각 줄의 하늘색 = 고르게 뽑은 15곳의 중간값
    const sky = (row, c) => {
      const v = [];
      for (let k = 0.5; k < 15; k++) v.push(buf[row + Math.floor(w * k / 15) * 4 + c]);
      return v.sort((a, b) => a - b)[7];
    };
    const rows = new Uint16Array(w); // 세로줄마다 '층의 색'인 픽셀 수
    let need = 1;
    for (let y = 0; y < h; y++) {
      const row = y * w * 4, R = sky(row, 0), G = sky(row, 1), B = sky(row, 2);
      // 낮(~36층): 구름·건물·무지개는 하늘만큼 밝고, 층에는 어디나 어두운 틀이 있다
      // 우주(37층~): 검은 층도 배경과 색이 다르다. 별은 작으므로 절반 이상 채워진 줄만 센다
      const dark = Math.min(100, G - 14), space = G < 60, diff = G < 35 ? 30 : 80;
      if (space) need = h / 2;
      for (let x = 0, i = row; x < w; x++, i += 4) {
        if (space ? Math.abs(buf[i] - R) + Math.abs(buf[i + 1] - G) + Math.abs(buf[i + 2] - B) > diff : buf[i + 1] < dark) rows[x]++;
      }
    }
    let best = null, start = -1, end = -1;
    const gap = Math.ceil(2.5 * s); // 층 안의 가는 세로 틀은 이어서 본다
    for (let x = 0; x < w; x++) {
      if (rows[x] < need) continue;
      if (start < 0 || x - end - 1 > gap) start = x;
      end = x;
      if (!best || end - start > best[1] - best[0]) best = [start, end];
    }
    if (!best || best[1] - best[0] < 4 * s) return null;
    return [(x0 + best[0] - W / 2) / s, (x0 + best[1] + 1 - W / 2) / s];
  };

  // 맨 위 = 움직이는 층, 그 아래 = 쌓을 목표. 두 층이 어긋난 거리를 돌려준다
  const measure = () => {
    for (let level = 5; level >= 1; level--) {
      const mover = findFloor(level);
      if (!mover) continue;
      const target = findFloor(level - 1);
      if (!target || Math.abs((mover[1] - mover[0]) - (target[1] - target[0])) > 3) return null; // 폭이 같아야 게임 중
      return (mover[0] + mover[1] - target[0] - target[1]) / 2;
    }
    return null;
  };

  const press = () => {
    const key = { key: ' ', code: 'Space', bubbles: true, cancelable: true };
    assisted = true;
    gl.canvas.dispatchEvent(new KeyboardEvent('keydown', key));
    gl.canvas.dispatchEvent(new KeyboardEvent('keyup', key));
  };

  // 게임이 한 프레임을 그린 직후 호출된다.
  // 화면에 그려진 위치가 곧 다음 입력의 판정 위치라서, 여기서 잰 값이 그대로 결과가 된다.
  const afterFrame = (now) => {
    if (!on || now - since < SETTLE) return;
    if (!gl) {
      if (!document.body || document.getElementById('status')) return; // 아직 로딩 중
      gl = document.getElementById('canvas').getContext('webgl2');
      if (!gl) return;
    }
    const d = measure();
    if (d === null) { last = null; steady = 0; return; }
    if (now - seen > 1000) since = now - SETTLE; // 새 게임의 첫 층
    seen = now;

    // 실제로 좌우로 움직이고 있을 때만 (타이틀·결과 화면에서 누르지 않도록)
    const dt = last ? now - last.now : 0, speed = dt > 0 ? Math.abs(d - last.d) / dt : 0; // 단위/ms
    steady = speed > 0.15 && speed < 2.6 ? steady + 1 : 0;
    last = { d, now };
    if (steady < 2) return;

    // 제한 시간은 4.8초. 처음엔 PERFECT만 노리고, 시간이 줄면 안 잘리는 범위, 마지막엔 가장 가까운 프레임
    const waited = now - since, px = Math.max(VIEW_W / gl.drawingBufferWidth, VIEW_H / gl.drawingBufferHeight); // 1픽셀의 크기(읽기 오차)
    const limit = waited < 3200 ? PERFECT - 0.7 * px : waited < 4100 ? GOOD - px : Math.max(GOOD, speed * dt / 2 + 1);
    if (Math.abs(d) > limit) return;
    press();
    since = now; last = null; steady = 0;
  };

  const raf = window.requestAnimationFrame.bind(window);
  window.requestAnimationFrame = (cb) => raf((t) => { const now = performance.now(); cb(t); afterFrame(now); });

  // 랭킹은 사람끼리 겨루는 곳이므로, 자동으로 쌓은 판은 서버에 등록하지 않는다 (기록은 이 브라우저에만 남음)
  const realFetch = window.fetch;
  window.fetch = function (input) {
    const path = new URL(input.url || input, location.href).pathname;
    if (path === '/api/run') assisted = on; // 새 판 시작
    if (assisted && /^\/api\/(run|score|name)$/.test(path)) return Promise.reject(new TypeError('자동 쌓기 판은 전송하지 않음'));
    return realFetch.apply(this, arguments);
  };

  /* ---------- 켜기/끄기 버튼 ---------- */
  const button = document.createElement('button');
  button.style.cssText = 'position:fixed;left:12px;bottom:12px;z-index:9999;padding:10px 14px;border:0;border-radius:999px;font:600 14px system-ui,sans-serif;color:#fff;cursor:pointer;box-shadow:0 2px 8px rgba(0,0,0,.3)';
  const paint = () => { button.textContent = `자동 쌓기 ${on ? 'ON' : 'OFF'}`; button.style.background = on ? '#e2012d' : '#555'; };
  const toggle = window.__t1auto = () => { on = !on; last = null; steady = 0; paint(); document.getElementById('canvas').focus(); };
  button.addEventListener('click', toggle);
  const mount = () => { paint(); document.body.appendChild(button); };
  if (document.body) mount(); else addEventListener('DOMContentLoaded', mount);
})();
