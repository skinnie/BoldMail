import net.rim.device.api.system.Bitmap;
import net.rim.device.api.ui.Font;
import net.rim.device.api.ui.Graphics;

// OS 7 can report a non-zero advance for a missing glyph. Compare actual
// pixels once per font, including blank output and paired missing boxes.
final class EmojiFont {
    private static int[] raster(Bitmap image,Graphics g,String text,int w,int h){
        g.setColor(0xffffff);g.fillRect(0,0,w,h);
        g.setColor(0);g.drawText(text,0,0);
        int[] pixels=new int[w*h];
        image.getARGB(pixels,0,w,0,0,w,h);
        return pixels;
    }
    private static boolean same(int[] a,int[] b){
        for(int i=0;i<a.length;i++)if(a[i]!=b[i])return false;
        return true;
    }
    static boolean[] check(Font font){
        boolean[] visible=new boolean[Emoji.symbols.length];
        try{
            int h=font.getHeight()+4,w=h*3;
            Bitmap image=new Bitmap(w,h);
            Graphics g=new Graphics(image);g.setFont(font);
            int[] blank=raster(image,g," ",w,h);
            int[] missing=raster(image,g,"\u0378",w,h);
            int[] pair=raster(image,g,"\ud83f\udffe",w,h);
            int[][] samples=new int[visible.length][];
            for(int i=0;i<visible.length;i++){
                int[] glyph=raster(image,g,Emoji.symbols[i],w,h);
                samples[i]=glyph;
                visible[i]=!same(glyph,blank)&&!same(glyph,missing)&&!same(glyph,pair);
                for(int j=0;j<i;j++)if(same(glyph,samples[j]))visible[i]=visible[j]=false;
            }
        }catch(Exception e){return new boolean[visible.length];}
        return visible;
    }
}
