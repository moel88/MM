"""
A look at Crazy Diamond's beatdown's painted backgrounds outside the game (2.178.0): the game's own shader
(shaders/core/diamond_beatdown_stage) drawn over the whole frame for a few of its modes and moments, laid side by side.
For tuning the shader in seconds instead of a capture. What it draws is NOT a game screen: never send it as a check of
the game (CLAUDE.md); nobody is drawn, and the overlays (blast, shards, glare) are laid over a plain grey sky.

    pip install moderngl
    xvfb-run -a python3 tools/stand/preview_diamond_stage.py OUT.png MODE:AGE[:GLOW[:ALPHA]] ...

Modes: 1 lunge, 2 side, 3 front, 4 blast, 5 shards, 6 glare (DiamondStage's numbers).
"""
import moderngl,numpy as np,sys,os
from PIL import Image
HERE=os.path.dirname(os.path.abspath(__file__))
CORE=os.path.join(HERE,'..','..','src','main','resources','assets','celestialfall','shaders','core')
W,H=960,540
CENTRE={1:(.5,.6),2:(.62,.5),3:(.5,.56),4:(.5,.5),5:(.5,.5),6:(.5,.5)}

def main():
    out=sys.argv[1];shots=[s.split(':') for s in sys.argv[2:]]
    ctx=moderngl.create_standalone_context(require=330)
    prog=ctx.program(vertex_shader=open(os.path.join(CORE,'diamond_beatdown_stage.vsh')).read(),
                     fragment_shader=open(os.path.join(CORE,'diamond_beatdown_stage.fsh')).read())
    quad=np.array([-1,-1,0,0,0,1,1,1,1, 1,-1,0,1,0,1,1,1,1, 1,1,0,1,1,1,1,1,1, -1,-1,0,0,0,1,1,1,1, 1,1,0,1,1,1,1,1,1, -1,1,0,0,1,1,1,1,1],'f4')
    vbo=ctx.buffer(quad.tobytes());vao=ctx.vertex_array(prog,[(vbo,'3f 2f 4f','Position','UV0','Color')])
    fbo=ctx.simple_framebuffer((W,H));images=[]
    for s in shots:
        mode=int(s[0]);age=float(s[1]);glow=float(s[2]) if len(s)>2 else 0.;alpha=float(s[3]) if len(s)>3 else 1.
        fbo.use();ctx.clear(.62,.66,.72,1.);ctx.enable(moderngl.BLEND);ctx.blend_func=moderngl.SRC_ALPHA,moderngl.ONE_MINUS_SRC_ALPHA
        def put(name,v):
            if name in prog:prog[name].value=v
        put('ScreenSize',(W,H));put('Mode',mode);put('Age',age);put('Seed',3.3);put('Center',CENTRE[mode])
        put('Ground',(.5,.7,.22));put('Glow',glow);put('Alpha',alpha);put('Jolt',(0.,0.))
        vao.render(moderngl.TRIANGLES)
        img=Image.frombytes('RGB',(W,H),fbo.read(components=3)).transpose(Image.FLIP_TOP_BOTTOM)
        images.append(img.resize((W//2,H//2)))
    cols=min(3,len(images));rows=(len(images)+cols-1)//cols
    sheet=Image.new('RGB',(cols*W//2,rows*H//2))
    for i,img in enumerate(images):sheet.paste(img,((i%cols)*W//2,(i//cols)*H//2))
    sheet.save(out)

main()
