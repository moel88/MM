"""
A look at Crazy Diamond's beatdown's painted backgrounds outside the game (2.177.0): the game's own shader
(shaders/core/diamond_beatdown_stage) drawn full screen in each of its modes, for tuning it in seconds instead of a
capture. What it draws is NOT a game screen: never send it as a check of the game (CLAUDE.md).

    pip install moderngl
    xvfb-run -a python3 tools/stand/preview_diamond_stage.py OUT.png [mode:age:glow[:alpha],...] [width x height]

alpha (default 1) is the overlay's share (the blast, 4, grows out of the middle with it), drawn over grey.

Modes: 1 the lunge, 2 the side, 3 the front, 4 the blast, 5 the shards. Each picture is one tile of OUT.png.
"""
import moderngl,numpy as np,sys,os
from PIL import Image
HERE=os.path.dirname(os.path.abspath(__file__))
CORE=os.path.join(HERE,'..','..','src','main','resources','assets','celestialfall','shaders','core')
def read(name):
    with open(os.path.join(CORE,name)) as f:return f.read()
def main():
    out=sys.argv[1]
    shots=(sys.argv[2] if len(sys.argv)>2 else '1:.2:0,2:.5:.6,3:1:.0,3:2.5:.7,4:.4:.3,5:.08:0').split(',')
    w,h=(int(v) for v in (sys.argv[3] if len(sys.argv)>3 else '480x270').split('x'))
    ctx=moderngl.create_standalone_context(require=330)
    prog=ctx.program(vertex_shader=read('diamond_beatdown_stage.vsh'),fragment_shader=read('diamond_beatdown_stage.fsh'))
    quad=np.array([-1,-1,0,0,0,1,1,1,1, 1,-1,0,1,0,1,1,1,1, -1,1,0,0,1,1,1,1,1, 1,1,0,1,1,1,1,1,1],'f4')
    vbo=ctx.buffer(quad.tobytes())
    vao=ctx.vertex_array(prog,[(vbo,'3f 2f 4f','Position','UV0','Color')])
    fbo=ctx.simple_framebuffer((w,h));fbo.use()
    tiles=[]
    for s in shots:
        mode,age,glow,*rest=s.split(':');alpha=float(rest[0]) if rest else 1.0
        def put(n,v):
            if n in prog:prog[n].value=v
        put('ScreenSize',(float(w),float(h)));put('Mode',int(mode));put('Age',float(age));put('Seed',3.0)
        put('Center',(.5,.55));put("Ground",(.50,.70,.22));put('Glow',float(glow));put('Alpha',alpha);put('Jolt',(0.0,0.0))
        fbo.clear(.2,.2,.2,1.)
        ctx.enable(moderngl.BLEND);ctx.blend_func=moderngl.SRC_ALPHA,moderngl.ONE_MINUS_SRC_ALPHA
        vao.render(moderngl.TRIANGLE_STRIP)
        img=Image.frombytes('RGB',(w,h),fbo.read(components=3)).transpose(Image.FLIP_TOP_BOTTOM)
        tiles.append(img)
    cols=2;rows=(len(tiles)+1)//2
    sheet=Image.new('RGB',(w*cols,h*rows),(0,0,0))
    for i,t in enumerate(tiles):sheet.paste(t,((i%cols)*w,(i//cols)*h))
    sheet.save(out)
    print(out)
if __name__=='__main__':main()
