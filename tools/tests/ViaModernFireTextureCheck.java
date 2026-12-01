package xyz.daikirai.via.modern;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Path;
import java.nio.file.Paths;
import javax.imageio.ImageIO;
/** Exercises the same Java 8 PNG decoder used by TextureUtil, without OpenGL. */
public final class ViaModernFireTextureCheck {
 public static void main(String[] args)throws Exception {
  Path root=Paths.get(args[0],"src/main/resources/assets/boop/textures");
  String[] names={"modern/block/fire_0.png","modern/block/fire_1.png","modern/blocks/soul_fire_0.png","modern/blocks/soul_fire_1.png"};
  int assertions=0;
  for(String name:names){
   BufferedImage image=ImageIO.read(root.resolve(name).toFile());
   if(image==null||!image.getColorModel().hasAlpha())throw new AssertionError("Java 8 must decode flame alpha: "+name);assertions++;
   int clear=0,visible=0;
   for(int y=0;y<image.getHeight();y++)for(int x=0;x<image.getWidth();x++){
    int alpha=image.getRGB(x,y)>>>24;if(alpha==0)clear++;else visible++;
   }
   if(clear==0||visible==0)throw new AssertionError("Flame needs visible and fully transparent texels: "+name);assertions++;
   if(image.getHeight()%image.getWidth()!=0)throw new AssertionError("Flame animation strip frames must be square");assertions++;
   if(!new File(root.resolve(name).toString()+".mcmeta").isFile())throw new AssertionError("Animation metadata missing: "+name);assertions++;
  }
  System.out.println("PASS ViaModernFireTextureCheck ("+assertions+" assertions; real Java PNG decoder; no OpenGL/server)");
 }
}
