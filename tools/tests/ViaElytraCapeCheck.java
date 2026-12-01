package boop.boop.cosmetic;

import java.util.Arrays;

/** Pixel-level checks for cape-only/custom and authored vanilla elytra atlases; no GL. */
public final class ViaElytraCapeCheck {
    private static int assertions;
    public static void main(String[] args) {
        for (int[] size : new int[][]{{64,32},{128,64},{256,128},{1024,512},{97,49}}) {
            int width=size[0],height=size[1];
            int[] cape=new int[width*height],wings=new int[cape.length];
            for (int y=0;y<height;y++) for(int x=0;x<width;x++) {
                double u=(x+.5)*64/width,v=(y+.5)*32/height;
                if(u<22&&v<17)cape[y*width+x]=0xFF000000|(x<<8)|y;
            }
            int[] saved=cape.clone();
            ElytraCapeAtlas.copy(cape,width,height,wings);
            require(Arrays.equals(cape,saved),"Conversion leaves source cape animation intact");
            checkPanel(cape,wings,width,height,24,34,1,11);
            checkPanel(cape,wings,width,height,36,46,12,22);
            require(wings[index(width,height,50,28)]==0,"Unused atlas remains transparent");
            cape[index(width,height,26,8)]=0x80ABCDEF;
            ElytraCapeAtlas.copy(cape,width,height,wings);
            require(Arrays.equals(cape,wings),"Authored native wing pixels and alpha are preserved exactly");
            Arrays.fill(cape,0);
            for(int y=0;y<height;y++)for(int x=0;x<width;x++)if((x+.5)*64/width<22&&(y+.5)*32/height<17)cape[y*width+x]=0xFF3366CC;
            ElytraCapeAtlas.copy(cape,width,height,wings);
            require(wings[index(width,height,28,10)]==0xFF3366CC,"Next animation frame replaces previous wing colors");
        }
        System.out.println("PASS ViaElytraCapeCheck ("+assertions+" assertions; five atlas sizes; pixel conversion and authored wing preservation; no GL or sockets)");
    }
    private static void checkPanel(int[] source,int[] target,int width,int height,int dx1,int dx2,int sx1,int sx2){
        for(int i=0;i<3;i++){
            double u=dx1+(dx2-dx1)*(i+.5)/3,v=2+20*(i+.5)/3;
            int x=Math.min(width-1,(int)(u*width/64)),y=Math.min(height-1,(int)(v*height/32));
            double actualU=(x+.5)*64/width,actualV=(y+.5)*32/height;
            int sx=Math.min(width-1,(int)((sx1+(actualU-dx1)*(sx2-sx1)/(dx2-dx1))*width/64));
            int sy=Math.min(height-1,(int)((1+(actualV-2)*16/20)*height/32));
            require(target[y*width+x]==source[sy*width+sx],"Wing panel samples the full original cape face");
            require((target[y*width+x]>>>24)==255,"Cape-only artwork produces visible wing faces");
        }
    }
    private static int index(int w,int h,double u,double v){return Math.min(h-1,(int)(v*h/32))*w+Math.min(w-1,(int)(u*w/64));}
    private static void require(boolean value,String message){assertions++;if(!value)throw new AssertionError(message);}
}
