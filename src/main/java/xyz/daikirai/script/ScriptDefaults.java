package xyz.daikirai.script;

import com.google.common.collect.Iterables;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.properties.Property;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collection;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Map.Entry;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.client.renderer.GLAllocation;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.PlayerCapabilities;
import net.minecraft.inventory.ContainerChest;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemSword;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C01PacketChatMessage;
import net.minecraft.network.play.client.C02PacketUseEntity;
import net.minecraft.network.play.client.C03PacketPlayer;
import net.minecraft.network.play.client.C07PacketPlayerDigging;
import net.minecraft.network.play.client.C08PacketPlayerBlockPlacement;
import net.minecraft.network.play.client.C09PacketHeldItemChange;
import net.minecraft.network.play.client.C0APacketAnimation;
import net.minecraft.network.play.client.C0BPacketEntityAction;
import net.minecraft.network.play.client.C0DPacketCloseWindow;
import net.minecraft.network.play.client.C0EPacketClickWindow;
import net.minecraft.network.play.client.C0FPacketConfirmTransaction;
import net.minecraft.network.play.client.C10PacketCreativeInventoryAction;
import net.minecraft.network.play.client.C13PacketPlayerAbilities;
import net.minecraft.network.play.client.C16PacketClientStatus;
import net.minecraft.network.play.client.C02PacketUseEntity.Action;
import net.minecraft.network.play.client.C03PacketPlayer.C04PacketPlayerPosition;
import net.minecraft.network.play.client.C03PacketPlayer.C05PacketPlayerLook;
import net.minecraft.network.play.client.C03PacketPlayer.C06PacketPlayerPosLook;
import net.minecraft.network.play.client.C16PacketClientStatus.EnumState;
import net.minecraft.network.play.server.S06PacketUpdateHealth;
import net.minecraft.network.play.server.S08PacketPlayerPosLook;
import net.minecraft.network.play.server.S09PacketHeldItemChange;
import net.minecraft.network.play.server.S12PacketEntityVelocity;
import net.minecraft.network.play.server.S23PacketBlockChange;
import net.minecraft.network.play.server.S27PacketExplosion;
import net.minecraft.network.play.server.S29PacketSoundEffect;
import net.minecraft.network.play.server.S2APacketParticles;
import net.minecraft.network.play.server.S3EPacketTeams;
import net.minecraft.potion.PotionEffect;
import net.minecraft.scoreboard.ScorePlayerTeam;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.tileentity.TileEntitySkull;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.StatCollector;
import net.minecraft.util.MovingObjectPosition.MovingObjectType;
import net.minecraftforge.client.ClientCommandHandler;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.Display;
import org.lwjgl.opengl.GL11;
import org.lwjgl.util.glu.Project;

public class ScriptDefaults implements Defaults {
   private static ExecutorService f117391;

   public static int mdd3633583e7d33() {
      return ScriptDefaults.inventory.getSize();
   }

   public static boolean m1af74fef8fc377() {
      return ScriptDefaults.client.allowEditing();
   }

   public static void m546db8b3dc50f4(ScriptDefaults.CPacket cPacket) {
      ScriptDefaults.client.sendPacket(cPacket);
   }

   public static boolean m4d9ecce632e9c8() {
      return ScriptDefaults.client.isSingleplayer();
   }

   public static void mac039f9b7d3ae3(String string, Object object) {
      ScriptDefaults.bridge.add(string, object);
   }

   public static void m3d0ce66b6ef37d() {
      ScriptDefaults.bridge.clear();
   }

   public static void mf33a824ef31eec(float f, float f2, float f3) {
      ScriptDefaults.gl.normal(f, f2, f3);
   }

   public static void m185ad04565aad7(String string, float f, float f2, float f3, int n, boolean bl) {
      ScriptDefaults.render.text(string, f, f2, f3, n, bl);
   }

   public static void protected_resetCache(boolean bl) {
      if (bl) {
         Iterator iterator = ScriptDefaults.Entity.access$100().entrySet().iterator();

         while (iterator.hasNext()) {
            Entry entry = (Entry)iterator.next();
            if (mc.field_71441_e.func_73045_a(((ScriptDefaults.Entity)entry.getValue()).entityId) == null) {
               iterator.remove();
            }
         }
      } else {
         ScriptDefaults.Entity.access$100().clear();
      }
   }

   public static Object[] m4f5cda78272a4d(double d) {
      return ScriptDefaults.client.raycastEntity(d);
   }

   public static void me892fc59daeb87(int n, float f) {
      ScriptDefaults.render.bloom.apply(n, f);
   }

   public static void mfa7a986f479fc5() {
      ScriptDefaults.client.swing();
   }

   public static void m2fc39d62d9f641(ScriptDefaults.Vec3 vec3, double d, double d2, int n, float f) {
      ScriptDefaults.render.drawBeam(vec3, d, d2, n, f);
   }

   public static void mde7d7e4a3985e8(boolean bl) {
      ScriptDefaults.gl.enableItemLighting(bl);
   }

   public static void m29132265b76392(double d, double d2) {
      ScriptDefaults.gl.texCoord2(d, d2);
   }

   public static void m953a5f7ddfc415(boolean bl) {
      ScriptDefaults.gl.scissor(bl);
   }

   public static void mdc3ab0a92aa4a4(double d) {
      ScriptDefaults.gl.lineWidth(d);
   }

   public static Map<String, Object> m00ad2a4437038f(String string) {
      return ScriptDefaults.modules.getSettings(string);
   }

   public static void md5e586c80dd84c(boolean bl, boolean bl2, boolean bl3, boolean bl4) {
      ScriptDefaults.gl.colorMask(bl, bl2, bl3, bl4);
   }

   public static boolean me3259e23ea00b4() {
      return ScriptDefaults.client.isFlying();
   }

   public static void me800e361c6285e(ScriptDefaults.Vec3 vec3) {
      ScriptDefaults.client.setMotion(vec3);
   }

   public static double mc1569e33fa2277(double d) {
      return Math.sin(d);
   }

   public static void meecca183577287(int n) {
      ScriptDefaults.client.removePotionEffect(n);
   }

   public static ScriptDefaults.ItemStack mf8330127bfd6f8(int n) {
      return ScriptDefaults.inventory.getStackInChestSlot(n);
   }

   public static String mdfd946b5a90474(String string, String string2) {
      return ScriptDefaults.modules.getSliderString(string, string2);
   }

   public static boolean m28a24107977ad8(String string) {
      return ScriptDefaults.client.isFriend(string);
   }

   public static double md7aaa2f08e71ca(String string, String string2) {
      return ScriptDefaults.modules.getSliderMax(string, string2);
   }

   public static int m4ab5a3282b8c47() {
      return ScriptDefaults.client.timeTag();
   }

   public static int m36e1e4a8abbf23(int n, int n2) {
      return ScriptDefaults.util.randomInt(n, n2);
   }

   public static boolean m1c968ea86f53ba(String string) {
      return ScriptDefaults.bridge.has(string);
   }

   public static int me330f9aed55da9() {
      return ScriptDefaults.gl.getBoundTexture();
   }

   public static void m5eba1266aa2c40(double d, double d2, double d3, double d4) {
      ScriptDefaults.gl.color(d, d2, d3, d4);
   }

   public static void m9b0e5e0b1bac1a(ScriptDefaults.Entity entity, int n, float f, boolean bl, boolean bl2) {
      ScriptDefaults.render.entity(entity, n, f, bl, bl2);
   }

   public static void m8e2c353266dfc0(double d, double d2, double d3, double d4, float f, int n) {
      ScriptDefaults.render.line2D(d, d2, d3, d4, f, n);
   }

   public static boolean m27f8906475f111() {
      return ScriptDefaults.client.isJump();
   }

   public static float mc15bbb9c75c1ca() {
      return ScriptDefaults.client.getForward();
   }

   public static void m8605b32c6a144d(String string, String string2) {
      ScriptDefaults.client.setTabName(string, string2);
   }

   public static void maf259e9b5e39ec(ScriptDefaults.CPacket cPacket) {
      ScriptDefaults.client.sendPacketNoEvent(cPacket);
   }

   public static void ma07fe23195153e(String string) {
      ScriptDefaults.client.removeFriend(string);
   }

   public static ScriptDefaults.Block me055b71d99fb47(int n, int n2, int n3) {
      return ScriptDefaults.world.getBlockAt(n, n2, n3);
   }

   public static int ma6212788a85c03(String string) {
      return ScriptDefaults.render.getThemeRGB(string);
   }

   public static void mc6b713c110a518(ScriptDefaults.Image image, float f, float f2, float f3, float f4) {
      ScriptDefaults.render.image(image, f, f2, f3, f4);
   }

   public static String m855b15bb2ae8a8() {
      return ScriptDefaults.world.getTitleText();
   }

   public static void me0a1c755ccff88(float f, float f2, float f3) {
      ScriptDefaults.gl.vertex3(f, f2, f3);
   }

   public static String m6b1068853973b1() {
      return ScriptDefaults.inventory.getChest();
   }

   public static Object med2be72c9bff0b(String string) {
      return ScriptDefaults.bridge.get(string);
   }

   public static int m7986035be6be7e(int n, int n2) {
      return Math.max(n, n2);
   }

   public static void me09283c565c742(double d, double d2, double d3) {
      ScriptDefaults.gl.scale(d, d2, d3);
   }

   public static boolean mef8419966fdac8() {
      return ScriptDefaults.client.isFacingDiagonal();
   }

   public static void mec665253088a75(String string, boolean bl) {
      ScriptDefaults.keybinds.setPressed(string, bl);
   }

   public static void m1ccc03bf1dcc02(float f) {
      ScriptDefaults.client.setRenderArmPitch(f);
   }

   public static boolean m3e922db3bd36db(String string) {
      return ScriptDefaults.client.runRavenCommand(string);
   }

   static ExecutorService access$200() {
      return f117391;
   }

   public static ScriptDefaults.Entity m4b5e8525dbfdfc() {
      return ScriptDefaults.modules.getAimAssistTarget();
   }

   public static void m04799cddcc8a7b(double d, double d2, double d3, double d4) {
      ScriptDefaults.gl.rotate(d, d2, d3, d4);
   }

   public static ScriptDefaults.Entity m98c33d21a00129() {
      return ScriptDefaults.modules.getKillAuraTarget();
   }

   public static float[] maee49d39b1f7df(ScriptDefaults.Vec3 vec3) {
      return ScriptDefaults.client.getRotations(vec3);
   }

   public static void m8c41e7a2f96bd3(String string, String string2, int n, int n2, int n3) {
      ScriptDefaults.world.displayTitleText(string, string2, n, n2, n3);
   }

   public static void m05e90ff16070da(ScriptDefaults.Vec3 vec3, float f, int n, float f2) {
      ScriptDefaults.render.tracer(vec3, f, n, f2);
   }

   public static double m351d12ebfcdc1f(String string, String string2) {
      return ScriptDefaults.modules.getSlider(string, string2);
   }

   public static void m0ecbf38f7d5747(String string) {
      ScriptDefaults.client.chat(string);
   }

   public static boolean mc586d0dc380c07() {
      return ScriptDefaults.client.allowFlying();
   }

   public static void m8c29e8614a0ef2(ScriptDefaults.Vec3 vec3, int n, boolean bl, boolean bl2) {
      ScriptDefaults.render.block(vec3, n, bl, bl2);
   }

   static ExecutorService access$202(ExecutorService executorService) {
      f117391 = executorService;
      return f117391;
   }

   public static void ma8f1a79fb233d3(ScriptDefaults.Entity entity) {
      ScriptDefaults.client.attack(entity);
   }

   public static void me395e4aff1afa9(int n, float f) {
      ScriptDefaults.render.blur.apply(n, f);
   }

   public static String m1c8bb2663e1742() {
      return ScriptDefaults.client.getVersion();
   }

   public static boolean m95afc2ac9f9f84() {
      return ScriptDefaults.modules.isScaffolding();
   }

   public static ScriptDefaults.Vec3 m16f2b0301ec88f() {
      return ScriptDefaults.modules.getWhitelistedBedPos();
   }

   public static void m6bab061890dc7c() {
      ScriptDefaults.keybinds.leftClick();
   }

   public static void m7d3d20b91b9cd4() {
      ScriptDefaults.client.jump();
   }

   public static void m29132265b76392(float f, float f2) {
      ScriptDefaults.gl.texCoord2(f, f2);
   }

   public static boolean m9d418a3b9fcbb6() {
      return ScriptDefaults.client.isCreative();
   }

   public static String m5e4509156c9320() {
      return ScriptDefaults.client.getDirection();
   }

   public static void mecc0542efd6108() {
      ScriptDefaults.gl.disableItemLighting();
   }

   public static void mecf90067eafae7() {
      ScriptDefaults.client.pling();
   }

   public static void m42729bbc9cb0a5() {
      ScriptDefaults.render.blur.prepare();
   }

   public static void m04799cddcc8a7b(float f, float f2, float f3, float f4) {
      ScriptDefaults.gl.rotate(f, f2, f3, f4);
   }

   public static double m854902085fd2c2(double d) {
      return Math.cos(d);
   }

   public static long mc8e4bee14e04e0() {
      return ScriptDefaults.client.getTotalMemory();
   }

   public static long mcc90058f464ac0() {
      return ScriptDefaults.client.getFreeMemory();
   }

   public static boolean m6dbc5b6f65b465(long l) {
      return ScriptDefaults.client.sleep(l);
   }

   public static void m80838a7cde9cf3(boolean bl) {
      ScriptDefaults.client.setSneak(bl);
   }

   public static void m68463e7ed61479(boolean bl) {
      ScriptDefaults.client.setJump(bl);
   }

   public static boolean m540db9ef457c96(String string) {
      return ScriptDefaults.client.runForgeCommand(string);
   }

   public static ScriptDefaults.Vec3 m561fb4b556a781() {
      return ScriptDefaults.client.getMotion();
   }

   public static int m453a86ec2d6a16(int n) {
      return Math.abs(n);
   }

   public static List<String> meb3ff1ee276835() {
      return ScriptDefaults.world.getScoreboard();
   }

   public static float medd3f4994c880b(float f, float f2) {
      return Math.min(f, f2);
   }

   public static boolean m281863e2efcda6() {
      return ScriptDefaults.world.exists();
   }

   public static double m453a86ec2d6a16(double d) {
      return Math.abs(d);
   }

   public static String md1b86243863a44() {
      return ScriptDefaults.client.getScreen();
   }

   public static void m05e90ff16070da(ScriptDefaults.Entity entity, float f, int n, float f2) {
      ScriptDefaults.render.tracer(entity, f, n, f2);
   }

   public static String getScriptName() {
      return ScriptBridge.getScriptName();
   }

   public static void m5eba1266aa2c40(int n) {
      ScriptDefaults.gl.color(n);
   }

   public static double medd3f4994c880b(double d, double d2) {
      return Math.min(d, d2);
   }

   public static String mebf2506b505f4b() {
      return ScriptDefaults.client.getServerIP();
   }

   public static void mb3e1a5077344ee(ScriptDefaults.Vec3 vec3, double d, int n, double d2, int n2) {
      ScriptDefaults.render.draw3DPolygon(vec3, d, n, d2, n2);
   }

   public static void mac039f9b7d3ae3(String string) {
      ScriptDefaults.bridge.add(string);
   }

   public static double m7986035be6be7e(double d, double d2) {
      return Math.max(d, d2);
   }

   public static Object ma9669d9f2a5ffe(String string) {
      return ScriptDefaults.bridge.remove(string);
   }

   public static long medd3f4994c880b(long l, long l2) {
      return Math.min(l, l2);
   }

   public static float[] m1827f9253f9864(ScriptDefaults.Vec3 vec3, String string) {
      return ScriptDefaults.client.getRotationsToBlock(vec3, string);
   }

   public static void m38bc00efa958fc(ScriptDefaults.ItemStack itemStack, float f, float f2, float f3) {
      ScriptDefaults.render.item(itemStack, f, f2, f3);
   }

   public static void m67e7e838f620c3(double d) {
      ScriptDefaults.client.setTimer(d);
   }

   public static void m0268d71e7608c3(float f) {
      ScriptDefaults.client.setStrafe(f);
   }

   public static void mec23a44e078eb3(double d) {
      ScriptDefaults.client.multiplyMotion(d);
   }

   public static List<ScriptDefaults.NetworkPlayer> m90948d6ff3e8fa() {
      return ScriptDefaults.world.getNetworkPlayers();
   }

   public static float m453a86ec2d6a16(float f) {
      return Math.abs(f);
   }

   public static void m8de38ef0beefb4(ScriptDefaults.Entity entity, int n, int n2, float f, float f2, int n3) {
      ScriptDefaults.render.entityGui(entity, n, n2, f, f2, n3);
   }

   public static String m64cc72e128f071() {
      return ScriptDefaults.config.getDirectory();
   }

   public static long m0b6c53e6038cb3() {
      return ScriptDefaults.client.getMaxMemory();
   }

   public static double m040a8eeaf7f24c(double d, double d2) {
      return Math.atan2(d, d2);
   }

   public static int m77f53666dde1e4() {
      return ScriptDefaults.client.getUID();
   }

   public static void m9866379cacfb36(float f, float f2, float f3, float f4, float f5, int n) {
      ScriptDefaults.render.roundedRect(f, f2, f3, f4, f5, n);
   }

   public static String mbaeb6f1b627814(String string) {
      return ScriptDefaults.util.strip(string);
   }

   public static boolean med53d00cb85603(String string, String string2) {
      return ScriptDefaults.modules.getButton(string, string2);
   }

   public static void mb7aa1d5d8e0d32(int n) {
      ScriptDefaults.gl.begin(n);
   }

   public static boolean m21eba45aea8060(String string) {
      return ScriptDefaults.keybinds.isPressed(string);
   }

   public static ScriptDefaults.ItemStack mcddb23d9d93af2(int n) {
      return ScriptDefaults.inventory.getStackInSlot(n);
   }

   public static void me09283c565c742(float f, float f2, float f3) {
      ScriptDefaults.gl.scale(f, f2, f3);
   }

   public static boolean m5f6dfdc85e1411() {
      return ScriptDefaults.client.isSneak();
   }

   public static void m2db878eb3da599(String string, String string2, boolean bl) {
      ScriptDefaults.modules.setButton(string, string2, bl);
   }

   public static double me1a1d4dcccfab5(double d) {
      return Math.tan(d);
   }

   public static ScriptDefaults.Block me055b71d99fb47(ScriptDefaults.Vec3 vec3) {
      return ScriptDefaults.world.getBlockAt(vec3);
   }

   public static void m05e90ff16070da(double d, double d2, double d3, float f, int n, float f2) {
      ScriptDefaults.render.tracer(d, d2, d3, f, n, f2);
   }

   public static int md954cf44f2f89b() {
      return ScriptDefaults.inventory.getSlot();
   }

   public static String m50c4ded863baed(String string) {
      return ScriptDefaults.config.get(string);
   }

   public static void mf2079d4b61ac85() {
      ScriptDefaults.world.clearTitleText();
   }

   public static boolean med58d44c6355fc() {
      return ScriptDefaults.client.isDiagonal();
   }

   public static long m871f660ab8aaa5(double d) {
      return Math.round(d);
   }

   public static long m453a86ec2d6a16(long l) {
      return Math.abs(l);
   }

   public static String m8921a371a8fe22(String string) {
      return ScriptDefaults.util.color(string);
   }

   public static double mdd9a49f77d375a(String string, String string2) {
      return ScriptDefaults.modules.getSliderInterval(string, string2);
   }

   public static double m2f24b888fe3f96(double d, int n) {
      return ScriptDefaults.util.round(d, n);
   }

   public static ScriptDefaults.Entity m290e3ed6a26d96() {
      return ScriptDefaults.modules.getBacktrackTarget();
   }

   public static int mc1c335986adfd9() {
      return ScriptDefaults.render.getFontHeight();
   }

   public static boolean mcb8294fd6e78fd(ScriptDefaults.Entity entity) {
      return ScriptDefaults.client.canSeeEntity(entity);
   }

   public static boolean mb6cb1cd3241227(int n) {
      return ScriptDefaults.keybinds.isMouseDown(n);
   }

   public static String m95650c6a61892e() {
      return ScriptDefaults.world.getTabFooter();
   }

   public static void m7b390610ce13f1(ScriptDefaults.Vec3 vec3, ScriptDefaults.Vec3 vec32, float f, int n) {
      ScriptDefaults.render.line3D(vec3, vec32, f, n);
   }

   public static void m2fbe45d8b38789(boolean bl) {
      ScriptDefaults.client.setFlying(bl);
   }

   public static ScriptDefaults.Vec3 mbaae2e9b6ce051() {
      return ScriptDefaults.modules.getBedAuraPosition();
   }

   public static void m1bbc8a0ce32204(boolean bl) {
      ScriptDefaults.gl.alpha(bl);
   }

   public static void m8246c06a696131(String string) {
      ScriptDefaults.modules.enable(string);
   }

   public static String me09691ac655c4c() {
      return ScriptDefaults.world.getSubtitleText();
   }

   public static void m953a5f7ddfc415(int n, int n2, int n3, int n4) {
      ScriptDefaults.gl.scissor(n, n2, n3, n4);
   }

   public static void me0952c6b0fb76a(float f, float f2) {
      ScriptDefaults.gl.vertex2(f, f2);
   }

   public static double m16a99ae0de7452(String string, String string2) {
      return ScriptDefaults.modules.getSliderMin(string, string2);
   }

   public static void m8c29e8614a0ef2(int n, int n2, int n3, int n4, boolean bl, boolean bl2) {
      ScriptDefaults.render.block(n, n2, n3, n4, bl, bl2);
   }

   public static boolean m24be62d71cc84c(String string) {
      return ScriptDefaults.gl.bindTexture(string);
   }

   public static void mf58ad24838894d(boolean bl) {
      ScriptDefaults.gl.lighting(bl);
   }

   public static void m2426d48c0afb22(int n) {
      ScriptDefaults.gl.disable(n);
   }

   public static void m472985965311d3(double d) {
      ScriptDefaults.client.setSpeedForward(d);
   }

   public static void mc954fdf467b8c9(boolean bl) {
      ScriptDefaults.client.dropItem(bl);
   }

   public static List<ScriptDefaults.Entity> m2878149fb33f9c() {
      return ScriptDefaults.world.getEntities();
   }

   public static void me0a1c755ccff88(double d, double d2, double d3) {
      ScriptDefaults.gl.vertex3(d, d2, d3);
   }

   public static double m1faebc42cb44d0(double d, double d2) {
      return ScriptDefaults.util.randomDouble(d, d2);
   }

   public static void m7099690dcd081f(boolean bl) {
      ScriptDefaults.gl.polygonOffset(bl);
   }

   public static void m6eb36c7aa4e10c(boolean bl) {
      ScriptDefaults.gl.cull(bl);
   }

   public static boolean mbd17e59e39c093(String string, String string2) {
      return ScriptDefaults.config.set(string, string2);
   }

   public static Map<String, List<String>> m83af62475f6081() {
      return ScriptDefaults.modules.getCategories();
   }

   public static String mde70cdae6121c9() {
      return ScriptDefaults.world.getDimension();
   }

   public static Object[] m2185c0d24cd9b7(double d) {
      return ScriptDefaults.client.raycastBlock(d);
   }

   public static void m1a50b61fe803b7(float f) {
      ScriptDefaults.client.setForward(f);
   }

   public static void m0dee334df8cbf8(String string) {
      ScriptDefaults.client.removeEnemy(string);
   }

   public static int medd3f4994c880b(int n, int n2) {
      return Math.min(n, n2);
   }

   public static ScriptDefaults.Entity mf5c3d5169e5fd4() {
      return ScriptDefaults.modules.getLagRangeTarget();
   }

   public static void me8fce7cd6becd0() {
      ScriptDefaults.gl.resetColor();
   }

   public static boolean m51699116dc0d32() {
      return ScriptDefaults.client.isMoving();
   }

   public static String m1141c097c1d56c(String string) {
      return ScriptDefaults.util.encodeb64(string);
   }

   public static boolean ma340d7b22f2cbd() {
      return ScriptDefaults.modules.isTowering();
   }

   public static int m871f660ab8aaa5(float f) {
      return Math.round(f);
   }

   public static int maa00019f32541b(String string) {
      return ScriptDefaults.keybinds.getKeycode(string);
   }

   public static void m6de92a3398625f(boolean bl) {
      ScriptDefaults.gl.blend(bl);
   }

   public static void mdc3ab0a92aa4a4(float f) {
      ScriptDefaults.gl.lineWidth(f);
   }

   public static void m8ed0a0604d0b3b(double d) {
      ScriptDefaults.client.setSpeed(d);
   }

   public static void m8df4a6c012f52c() {
      ScriptDefaults.gl.pop();
   }

   public static void md4e19304382adf() {
      ScriptDefaults.client.swingReset();
   }

   public static boolean m4244608c71e6e5(ScriptDefaults.Vec3 vec3, String string, ScriptDefaults.Vec3 vec32) {
      return ScriptDefaults.client.placeBlock(vec3, string, vec32);
   }

   public static void mef74bbf389a75c(int n) {
      ScriptDefaults.inventory.setSlot(n);
   }

   public static int m0d3e2df49b5358(String string) {
      return ScriptDefaults.render.getFontWidth(string);
   }

   public static void me2100da9b36a7a(boolean bl) {
      ScriptDefaults.client.setSprinting(bl);
   }

   public static String m51e8a7d3c9bf42() {
      return getScriptName();
   }

   public static float[] ma6a5b35d1711dd() {
      return ScriptDefaults.modules.getBedAuraProgress();
   }

   public static void mcfd033cca02a03() {
      ScriptDefaults.keybinds.rightClick();
   }

   public static boolean me0ef0d2d6d8947(String string) {
      return ScriptDefaults.modules.isEnabled(string);
   }

   public static void md5f03fca9857d7(Object object) {
      ScriptDefaults.client.log(object);
   }

   public static ScriptDefaults.Vec3 m282ffeba28dcb5(double d, double d2, double d3, int n, float f) {
      return ScriptDefaults.render.worldToScreen(d, d2, d3, n, f);
   }

   public static ScriptDefaults.Entity ma1da5bf03ec1d5() {
      return ScriptDefaults.client.getPlayer();
   }

   public static void protected_setupCache() {
      if (ScriptDefaults.keybinds.access$000().isEmpty()) {
         for (KeyBinding keyBinding : mc.field_71474_y.field_74324_K) {
            String string = keyBinding.func_151464_g().replaceFirst("key\\.", "");
            ScriptDefaults.keybinds.access$000().put(string, keyBinding);
         }
      }
   }

   public static void m2fc39d62d9f641(double d, double d2, double d3, double d4, double d5, int n, float f) {
      ScriptDefaults.render.drawBeam(d, d2, d3, d4, d5, n, f);
   }

   public static void m3fca3d49bc5c40(String string, float f, float f2) {
      ScriptDefaults.client.playSound(string, f, f2);
   }

   public static void m8d292598440528(int n) {
      ScriptDefaults.gl.bindTextureId(n);
   }

   public static long mf05c888f157741() {
      return ScriptDefaults.client.nanoTime();
   }

   public static List<ScriptDefaults.Entity> m30fd0ef1340249() {
      return ScriptDefaults.world.getPlayerEntities();
   }

   public static void ma03258600c2d43() {
      ScriptDefaults.gl.push();
   }

   public static void m273b7e3f39ca1e(String string) {
      ScriptDefaults.modules.disable(string);
   }

   public static int m3864f8b6ab2ac5() {
      return ScriptDefaults.inventory.getChestSize();
   }

   public static void mb336c0d5a55ff1(ScriptDefaults.SPacket sPacket) {
      ScriptDefaults.client.processPacket(sPacket);
   }

   public static float m7986035be6be7e(float f, float f2) {
      return Math.max(f, f2);
   }

   public static void mf33a824ef31eec(double d, double d2, double d3) {
      ScriptDefaults.gl.normal(d, d2, d3);
   }

   public static String m65fddd71d64518() {
      return ScriptDefaults.inventory.getContainer();
   }

   public static void mc57265675f94e9(double d, double d2, double d3) {
      ScriptDefaults.gl.translate(d, d2, d3);
   }

   public static boolean m7f9bd98a84114e(double d, double d2, double d3, double d4, double d5, double d6) {
      return ScriptDefaults.render.isInView(d, d2, d3, d4, d5, d6);
   }

   public static void mb3e1a5077344ee(double d, double d2, double d3, double d4, int n, double d5, int n2) {
      ScriptDefaults.render.draw3DPolygon(d, d2, d3, d4, n, d5, n2);
   }

   public static void m7099690dcd081f(float f, float f2) {
      ScriptDefaults.gl.polygonOffset(f, f2);
   }

   public static String m512063da427e55() {
      return ScriptDefaults.world.getTabHeader();
   }

   public static boolean m7f9bd98a84114e(ScriptDefaults.Entity entity) {
      return ScriptDefaults.render.isInView(entity);
   }

   public static boolean m70b304793c2be6(String string) {
      return ScriptDefaults.client.isEnemy(string);
   }

   public static double[] mc9cc9ee3c096ef() {
      return ScriptDefaults.render.getRotations();
   }

   public static void m5f938e6a2bf3dc() {
      ScriptDefaults.render.bloom.prepare();
   }

   public static float m553f62a0e7c256() {
      return ScriptDefaults.client.getRenderArmPitch();
   }

   public static double m3fd9a8cdd0b860(double d) {
      return Math.sqrt(d);
   }

   public static void m59b52fda01d0c1(String string) {
      ScriptDefaults.client.addEnemy(string);
   }

   public static int m7b6f4c4f4213df() {
      return ScriptDefaults.client.getFPS();
   }

   public static float m7e79b326fc6e30() {
      return ScriptDefaults.client.getStrafe();
   }

   public static void m3820eb7af2f4de(Object object) {
      ScriptDefaults.client.print(object);
   }

   public static void m847f3ea4155e20(boolean bl) {
      ScriptDefaults.gl.texture2d(bl);
   }

   public static void ma79704fafafda0() {
      ScriptDefaults.inventory.open();
   }

   public static String m83eba01017358a() {
      return ScriptDefaults.client.getUser();
   }

   public static void mc57265675f94e9(float f, float f2, float f3) {
      ScriptDefaults.gl.translate(f, f2, f3);
   }

   public static boolean m3cb75614ee4976(int n) {
      return ScriptDefaults.keybinds.isKeyDown(n);
   }

   public static void m6acae7cce7b395(Runnable runnable) {
      ScriptDefaults.client.async(runnable);
   }

   public static void mbc99457df9804f(boolean bl) {
      ScriptDefaults.gl.lineSmooth(bl);
   }

   public static void m667a512a1583a1(int n, int n2, int n3) {
      ScriptDefaults.inventory.click(n, n2, n3);
   }

   public static void mc9e9651588b2cd(boolean bl) {
      ScriptDefaults.gl.depth(bl);
   }

   public static Object[] m2185c0d24cd9b7(double d, float f, float f2) {
      return ScriptDefaults.client.raycastBlock(d, f, f2);
   }

   public static float[] md76d1acc7d335e(ScriptDefaults.Entity entity) {
      return ScriptDefaults.client.getRotationsToEntity(entity);
   }

   public static long mf2e1f6b7d7175f() {
      return ScriptDefaults.client.time();
   }

   public static ScriptDefaults.Vec3 m282ffeba28dcb5(ScriptDefaults.Vec3 vec3, int n, float f) {
      return ScriptDefaults.render.worldToScreen(vec3, n, f);
   }

   public static void m6dc53bb6d3e9a0(int n) {
      ScriptDefaults.gl.enable(n);
   }

   public static void me800e361c6285e(double d, double d2, double d3) {
      ScriptDefaults.client.setMotion(d, d2, d3);
   }

   public static void mfc369f2f7806b9(boolean bl) {
      ScriptDefaults.gl.depthMask(bl);
   }

   public static void mbc0ea1e8a151f8(String string, String string2, double d) {
      ScriptDefaults.modules.setSlider(string, string2, d);
   }

   public static String m19faf4ecb4ba48(ScriptDefaults.PlayerState playerState) {
      return ScriptDefaults.client.getServerDirection(playerState);
   }

   public static void m5eba1266aa2c40(float f, float f2, float f3, float f4) {
      ScriptDefaults.gl.color(f, f2, f3, f4);
   }

   public static void mff16ce049ee001(float f, float f2, float f3, float f4, int n) {
      ScriptDefaults.render.rect(f, f2, f3, f4, n);
   }

   public static void m7b390610ce13f1(double d, double d2, double d3, double d4, double d5, double d6, float f, int n) {
      ScriptDefaults.render.line3D(d, d2, d3, d4, d5, d6, f, n);
   }

   public static long m7986035be6be7e(long l, long l2) {
      return Math.max(l, l2);
   }

   public static List<String> mdfecbab2d0614d() {
      return ScriptDefaults.inventory.getBookContents();
   }

   public static boolean m08cc5285f9c491(ScriptDefaults.Entity entity) {
      return ScriptDefaults.world.isValidEntity(entity);
   }

   public static int[] m9d43496368ef56() {
      return ScriptDefaults.keybinds.getMousePosition();
   }

   public static int[] m18c1a7869e06b8() {
      return ScriptDefaults.client.getDisplaySize();
   }

   public static void m6819a202b32c17() {
      ScriptDefaults.client.closeScreen();
   }

   public static float[] m1827f9253f9864(ScriptDefaults.Vec3 vec3) {
      return ScriptDefaults.client.getRotationsToBlock(vec3);
   }

   public static ScriptDefaults.Vec3 m184663ac3accc6() {
      return ScriptDefaults.render.getPosition();
   }

   public static void m5eba1266aa2c40(int n, int n2, int n3, int n4) {
      ScriptDefaults.gl.color(n, n2, n3, n4);
   }

   public static String mfd44150f0ec073() {
      return ScriptDefaults.world.getMode();
   }

   public static void mcde6e3f1988429(int n) {
      ScriptDefaults.gl.depthFunc(n);
   }

   public static void me383a8a14f149b() {
      ScriptDefaults.gl.end();
   }

   public static Map<String, List<String>> mc42e80c3dcf47d() {
      return ScriptDefaults.world.getTeams();
   }

   public static String ma66488b570e2f5(String string) {
      return ScriptDefaults.util.decodeb64(string);
   }

   public static Object[] m4f5cda78272a4d(double d, float f, float f2) {
      return ScriptDefaults.client.raycastEntity(d, f, f2);
   }

   public static void me0952c6b0fb76a(double d, double d2) {
      ScriptDefaults.gl.vertex2(d, d2);
   }

   public static ScriptDefaults.Entity mbb65122787aa51(int n) {
      return ScriptDefaults.world.getEntityById(n);
   }

   public static List<ScriptDefaults.TileEntity> mca3366b26c7d6f() {
      return ScriptDefaults.world.getTileEntities();
   }

   public static void mcc178139d03b37(String string) {
      ScriptDefaults.client.addFriend(string);
   }

   public static double m9e30ee825cc7a8(double d) {
      return Math.toRadians(d);
   }

   public static class Block {
      public double height;
      private IBlockState state;
      public double length;
      public String name;
      public double width;
      public String type;
      public boolean interactable;
      public int variant;

      @Override
      public String toString() {
         return "Block(" + this.type + "," + this.name + ")";
      }

      public Block(IBlockState iBlockState) {
         net.minecraft.block.Block block = iBlockState.func_177230_c();
         this.type = block.getClass().getSimpleName();
         this.name = ScriptUtil.stripNamespace(block.getRegistryName());
         this.variant = block.func_176201_c(iBlockState);
         this.interactable = ScriptBridge.canInteract(block);
         this.height = block.func_149669_A();
         this.width = block.func_149753_y();
         this.length = block.func_149693_C();
      }

      public Block(int n, int n2, int n3) {
         this(Defaults.mc.field_71441_e.func_180495_p(new BlockPos(n, n2, n3)));
      }
   }

   public static class C01 extends ScriptDefaults.CPacket {
      public String message;

      private static C01PacketChatMessage create(String string) {
         return new C01PacketChatMessage(string);
      }

      public C01(byte by, C01PacketChatMessage c01PacketChatMessage) {
         super(c01PacketChatMessage);
         this.message = c01PacketChatMessage.func_149439_c();
      }

      public C01(String string) {
         super(create(string));
      }
   }

   public static class C02 extends ScriptDefaults.CPacket {
      public String action;
      public ScriptDefaults.Vec3 hitVec;
      public ScriptDefaults.Entity entity;

      public C02(byte by, C02PacketUseEntity c02PacketUseEntity) {
         super(c02PacketUseEntity);
         this.entity = ScriptDefaults.Entity.of(c02PacketUseEntity.func_149564_a(Defaults.mc.field_71441_e));
         this.action = c02PacketUseEntity.func_149565_c().name();
         if (c02PacketUseEntity.func_179712_b() != null) {
            this.hitVec = new ScriptDefaults.Vec3(
               c02PacketUseEntity.func_179712_b().field_72450_a,
               c02PacketUseEntity.func_179712_b().field_72448_b,
               c02PacketUseEntity.func_179712_b().field_72449_c
            );
         }
      }

      private static C02PacketUseEntity create(ScriptDefaults.Entity entity, String string, ScriptDefaults.Vec3 vec3) {
         return vec3 == null
            ? new C02PacketUseEntity(ScriptDefaults.Entity.access$300(entity), ScriptUtil.enumByName(Action.class, string))
            : new C02PacketUseEntity(ScriptDefaults.Entity.access$300(entity), ScriptDefaults.Vec3.getVec3(vec3));
      }

      public C02(ScriptDefaults.Entity entity, String string, ScriptDefaults.Vec3 vec3) {
         super(create(entity, string, vec3));
      }
   }

   public static class C03 extends ScriptDefaults.CPacket {
      public boolean ground;
      public boolean moving;
      public float yaw;
      public boolean rotating;
      public float pitch;
      public ScriptDefaults.Vec3 position;

      public C03(byte by, C03PacketPlayer c03PacketPlayer) {
         super(c03PacketPlayer);
         this.position = new ScriptDefaults.Vec3(c03PacketPlayer.func_149464_c(), c03PacketPlayer.func_149467_d(), c03PacketPlayer.func_149472_e());
         this.yaw = c03PacketPlayer.func_149462_g();
         this.pitch = c03PacketPlayer.func_149470_h();
         this.ground = c03PacketPlayer.func_149465_i();
         this.moving = c03PacketPlayer.func_149466_j();
         this.rotating = c03PacketPlayer.func_149463_k();
      }

      public C03(ScriptDefaults.Vec3 vec3, boolean bl) {
         super(new C04PacketPlayerPosition(vec3.x, vec3.y, vec3.z, bl));
      }

      public C03(ScriptDefaults.Vec3 vec3, float f, float f2, boolean bl) {
         super(new C06PacketPlayerPosLook(vec3.x, vec3.y, vec3.z, f, f2, bl));
      }

      public C03(float f, float f2, boolean bl) {
         super(new C05PacketPlayerLook(f, f2, bl));
      }

      public C03(boolean bl) {
         super(new C03PacketPlayer(bl));
      }
   }

   public static class C07 extends ScriptDefaults.CPacket {
      public ScriptDefaults.Vec3 position;
      public String facing;
      public String status;

      private static C07PacketPlayerDigging create(ScriptDefaults.Vec3 vec3, String string, String string2) {
         return new C07PacketPlayerDigging(
            ScriptUtil.enumByName(net.minecraft.network.play.client.C07PacketPlayerDigging.Action.class, string),
            vec3 == null ? null : ScriptDefaults.Vec3.getBlockPos(vec3),
            ScriptUtil.enumByName(EnumFacing.class, string2)
         );
      }

      public C07(ScriptDefaults.Vec3 vec3, String string, String string2) {
         super(create(vec3, string, string2));
      }

      public C07(byte by, C07PacketPlayerDigging c07PacketPlayerDigging) {
         super(c07PacketPlayerDigging);
         this.position = new ScriptDefaults.Vec3(c07PacketPlayerDigging.func_179715_a());
         this.facing = c07PacketPlayerDigging.func_179714_b().name();
         this.status = c07PacketPlayerDigging.func_180762_c().name();
      }
   }

   public static class C08 extends ScriptDefaults.CPacket {
      public ScriptDefaults.Vec3 position;
      public ScriptDefaults.Vec3 offset;
      public int direction;
      public ScriptDefaults.ItemStack itemStack;

      private static C08PacketPlayerBlockPlacement create(ScriptDefaults.ItemStack itemStack, ScriptDefaults.Vec3 vec3, int n, ScriptDefaults.Vec3 vec32) {
         return new C08PacketPlayerBlockPlacement(
            vec3 == null ? null : ScriptDefaults.Vec3.getBlockPos(vec3),
            n,
            itemStack == null ? null : itemStack.itemStack,
            (float)vec32.x,
            (float)vec32.y,
            (float)vec32.z
         );
      }

      public C08(byte by, C08PacketPlayerBlockPlacement c08PacketPlayerBlockPlacement) {
         super(c08PacketPlayerBlockPlacement);
         this.itemStack = ScriptDefaults.ItemStack.of(c08PacketPlayerBlockPlacement.func_149574_g());
         this.position = new ScriptDefaults.Vec3(c08PacketPlayerBlockPlacement.func_179724_a());
         this.offset = new ScriptDefaults.Vec3(
            c08PacketPlayerBlockPlacement.func_149573_h(), c08PacketPlayerBlockPlacement.func_149569_i(), c08PacketPlayerBlockPlacement.func_149575_j()
         );
         this.direction = c08PacketPlayerBlockPlacement.func_149568_f();
      }

      public C08(ScriptDefaults.ItemStack itemStack, ScriptDefaults.Vec3 vec3, int n, ScriptDefaults.Vec3 vec32) {
         super(create(itemStack, vec3, n, vec32));
      }

      public C08(ScriptDefaults.ItemStack itemStack) {
         super(new C08PacketPlayerBlockPlacement(itemStack == null ? null : itemStack.itemStack));
      }
   }

   public static class C09 extends ScriptDefaults.CPacket {
      public int slot;

      public C09(byte by, C09PacketHeldItemChange c09PacketHeldItemChange) {
         super(c09PacketHeldItemChange);
         this.slot = c09PacketHeldItemChange.func_149614_c();
      }

      private static C09PacketHeldItemChange create(int n) {
         return new C09PacketHeldItemChange(n);
      }

      public C09(int n) {
         super(create(n));
      }
   }

   public static class C0A extends ScriptDefaults.CPacket {
      public C0A(byte by, C0APacketAnimation c0APacketAnimation) {
         super(c0APacketAnimation);
      }

      public C0A() {
         super(new C0APacketAnimation());
      }
   }

   public static class C0B extends ScriptDefaults.CPacket {
      public int horsepower;
      public String action;

      public C0B(String string, int n) {
         super(create(string, n));
      }

      public C0B(byte by, C0BPacketEntityAction c0BPacketEntityAction) {
         super(c0BPacketEntityAction);
         this.action = c0BPacketEntityAction.func_180764_b().name();
         this.horsepower = c0BPacketEntityAction.func_149512_e();
      }

      private static C0BPacketEntityAction create(String string, int n) {
         return new C0BPacketEntityAction(
            Defaults.mc.field_71439_g, ScriptUtil.enumByName(net.minecraft.network.play.client.C0BPacketEntityAction.Action.class, string), n
         );
      }
   }

   public static class C0D extends ScriptDefaults.CPacket {
      public int windowId;

      public C0D(int n) {
         super(create(n));
      }

      private static C0DPacketCloseWindow create(int n) {
         return new C0DPacketCloseWindow(n);
      }

      public C0D(byte by, C0DPacketCloseWindow c0DPacketCloseWindow) {
         super(c0DPacketCloseWindow);

         try {
            this.windowId = ScriptReflection.WINDOW_ID.get().getInt(c0DPacketCloseWindow);
         } catch (Exception var4) {
         }
      }
   }

   public static class C0E extends ScriptDefaults.CPacket {
      public int slot;
      public int windowId;
      public int mode;
      public int button;
      public short action;
      public ScriptDefaults.ItemStack itemStack;

      private static C0EPacketClickWindow create(int n, int n2, int n3, int n4, ScriptDefaults.ItemStack itemStack) {
         short s2 = Defaults.mc.field_71439_g.field_71070_bA.func_75136_a(Defaults.mc.field_71439_g.field_71071_by);
         return new C0EPacketClickWindow(n, n2, n3, n4, itemStack == null ? null : itemStack.itemStack, s2);
      }

      public C0E(int n, int n2, int n3, int n4, ScriptDefaults.ItemStack itemStack) {
         super(create(n, n2, n3, n4, itemStack));
      }

      public C0E(byte by, C0EPacketClickWindow c0EPacketClickWindow) {
         super(c0EPacketClickWindow);
         this.windowId = c0EPacketClickWindow.func_149548_c();
         this.slot = c0EPacketClickWindow.func_149544_d();
         this.button = c0EPacketClickWindow.func_149543_e();
         this.mode = c0EPacketClickWindow.func_149542_h();
         this.action = c0EPacketClickWindow.func_149547_f();
         this.itemStack = ScriptDefaults.ItemStack.of(c0EPacketClickWindow.func_149546_g());
      }
   }

   public static class C0F extends ScriptDefaults.CPacket {
      public int windowId;
      public short uid;
      private static int f116672 = 967807655;
      private static int f116673 = Integer.reverse(1699345820);

      public C0F(int n, short s2) {
         super(create(n, s2));
      }

      private static C0FPacketConfirmTransaction create(int n, short s2) {
         return new C0FPacketConfirmTransaction(n, s2, true);
      }

      public C0F(byte by, C0FPacketConfirmTransaction c0FPacketConfirmTransaction) {
         super(c0FPacketConfirmTransaction);
         this.windowId = c0FPacketConfirmTransaction.func_149532_c();
         this.uid = c0FPacketConfirmTransaction.func_149533_d();
      }
   }

   public static class C10 extends ScriptDefaults.CPacket {
      public ScriptDefaults.ItemStack itemStack;
      public int slot;

      public C10(int n, ScriptDefaults.ItemStack itemStack) {
         super(create(n, itemStack));
      }

      public C10(byte by, C10PacketCreativeInventoryAction c10PacketCreativeInventoryAction) {
         super(c10PacketCreativeInventoryAction);
         this.slot = c10PacketCreativeInventoryAction.func_149627_c();
         this.itemStack = ScriptDefaults.ItemStack.of(c10PacketCreativeInventoryAction.func_149625_d());
      }

      private static C10PacketCreativeInventoryAction create(int n, ScriptDefaults.ItemStack itemStack) {
         return new C10PacketCreativeInventoryAction(n, itemStack == null ? null : itemStack.itemStack);
      }
   }

   public static class C13 extends ScriptDefaults.CPacket {
      public boolean creativeMode;
      public float flySpeed;
      public boolean flying;
      public boolean invulnerable;
      public float walkSpeed;
      public boolean allowFlying;

      public C13(boolean bl, boolean bl2, boolean bl3, boolean bl4, float f, float f2) {
         super(create(bl, bl2, bl3, bl4, f, f2));
      }

      public C13(byte by, C13PacketPlayerAbilities c13PacketPlayerAbilities) {
         super(c13PacketPlayerAbilities);
         this.invulnerable = c13PacketPlayerAbilities.func_149494_c();
         this.flying = c13PacketPlayerAbilities.func_149488_d();
         this.allowFlying = c13PacketPlayerAbilities.func_149486_e();
         this.creativeMode = c13PacketPlayerAbilities.func_149484_f();

         try {
            this.flySpeed = ScriptReflection.FLY_SPEED.get().getFloat(c13PacketPlayerAbilities);
            this.walkSpeed = ScriptReflection.WALK_SPEED.get().getFloat(c13PacketPlayerAbilities);
         } catch (Exception var4) {
         }
      }

      private static C13PacketPlayerAbilities create(boolean bl, boolean bl2, boolean bl3, boolean bl4, float f, float f2) {
         PlayerCapabilities playerCapabilities = new PlayerCapabilities();
         playerCapabilities.field_75102_a = bl;
         playerCapabilities.field_75100_b = bl2;
         playerCapabilities.field_75101_c = bl3;
         playerCapabilities.field_75098_d = bl4;
         playerCapabilities.func_75092_a(f);
         playerCapabilities.func_82877_b(f2);
         return new C13PacketPlayerAbilities(playerCapabilities);
      }
   }

   public static class C16 extends ScriptDefaults.CPacket {
      public String status;

      private static C16PacketClientStatus create(String string) {
         return new C16PacketClientStatus(ScriptUtil.enumByName(EnumState.class, string));
      }

      public C16(byte by, C16PacketClientStatus c16PacketClientStatus) {
         super(c16PacketClientStatus);
         this.status = c16PacketClientStatus.func_149435_c().name();
      }

      public C16(String string) {
         super(create(string));
      }
   }

   public static class CPacket {
      public String name;
      protected Packet packet;

      public CPacket(Packet packet) {
         this.packet = packet;
         this.name = packet.getClass().getSimpleName();
      }

      @Override
      public String toString() {
         return "CPacket(" + this.name + ")";
      }
   }

   public static class Entity {
      public boolean isLiving;
      private static HashMap<Integer, ScriptDefaults.Entity> cacheMap = new HashMap<>();
      public boolean isPlayer;
      public int entityId;
      private net.minecraft.entity.Entity entity;
      public String type;
      public boolean isUser;
      private static int f116751 = 327634749;
      private static int f116752 = Integer.reverse(1022550472);
      private static int f116753 = Integer.reverse(596293183);
      private static int f116754 = Integer.reverse(596293183);
      private static int f116755 = 1045012090;
      private static int f116756 = -1045012091;
      private static int f116757 = Integer.reverse(-647061326);
      private static int f116758 = Integer.reverse(1500422322);
      private static int f116759 = Integer.reverse(-1357295303);
      private static int f116760 = Integer.reverse(-1357295303);
      private static float f116761 = Float.intBitsToFloat(-1082130432);
      private static int f116762 = Integer.reverse(-141802682);
      private static int f116763 = Integer.reverse(141802681);
      private static int f116764 = Integer.reverse(-1948914726);
      private static int f116765 = Integer.reverse(-1412043814);
      private static int f116766 = 1132479287;
      private static int f116767 = Integer.reverse(-322829886);
      private static int f116768 = Integer.reverse(-131265164);
      private static int f116769 = 783332382;
      private static int f116770 = 844481821;
      private static int f116771 = 844481823;
      private static int f116772 = 654928455;
      private static int f116773 = 654928452;
      private static float f116774 = Float.intBitsToFloat(-1082130432);
      private static int f116775 = Integer.reverse(-356670856);
      private static int f116776 = Integer.reverse(1790812792);
      private static int f116777 = Integer.reverse(-1383199367);
      private static int f116778 = Integer.reverse(-1383199367);
      private static double f116779 = Double.longBitsToDouble(Long.reverse(11266L));
      private static float f116780 = Float.intBitsToFloat(Integer.reverse(509));
      private static int f116781 = 1596053869;
      private static int f116782 = Integer.reverse(916161786);
      private static int f116783 = Integer.reverse(-530369531);
      private static int f116784 = Integer.reverse(-530369531);
      private static int f116785 = 208666879;
      private static int f116786 = Integer.reverse(2130710064);
      private static int f116787 = -687277157;
      private static int f116788 = -687277157;
      private static double f116789 = Double.longBitsToDouble(Long.reverse(2044L));
      private static int f116790 = Integer.reverse(-582329584);
      private static int f116791 = Integer.reverse(1565154064);
      private static int f116792 = Integer.reverse(-1046736239);
      private static int f116793 = -1991755389;
      private static int f116794 = 144075669;
      private static int f116795 = 144075668;
      private static int f116796 = 396079810;
      private static int f116797 = 396079810;
      private static int f116798 = Integer.reverse(-1821707990);
      private static int f116799 = -1418680010;
      private static int f116800 = Integer.reverse(43579825);
      private static int f116801 = Integer.reverse(-2103903823);
      private static int f116802 = -1906053173;
      private static int f116803 = Integer.reverse(-738736527);
      private static int f116804 = Integer.reverse(-2078830920);
      private static int f116805 = Integer.reverse(68652728);
      private static int f116806 = 418047549;
      private static int f116807 = 418047549;
      private static int f116808 = 1169925767;
      private static int f116809 = 1169925766;
      private static int f116810 = Integer.reverse(1641467083);
      private static int f116811 = Integer.reverse(1641467083);
      private static int f116812 = 211024220;
      private static int f116813 = -211024221;
      private static float f116814 = Float.intBitsToFloat(-1082130432);
      private static int f116815 = 276246059;
      private static int f116816 = 276246056;

      public void setYaw(float f) {
         this.entity.field_70177_z = f;
      }

      public boolean isHoldingWeapon() {
         return this.isLiving && ScriptBridge.isHoldingWeapon((EntityLivingBase)this.entity);
      }

      public void setPitch(float f) {
         this.entity.field_70125_A = f;
      }

      public int getStackSize() {
         return this.entity instanceof EntityItem ? ((EntityItem)this.entity).func_92059_d().field_77994_a : -1;
      }

      public boolean isSleeping() {
         return this.isPlayer && ((EntityPlayer)this.entity).func_70608_bn();
      }

      public String getDisplayName() {
         return this.entity instanceof EntityItem ? ((EntityItem)this.entity).func_92059_d().func_82833_r() : this.entity.func_145748_c_().func_150260_c();
      }

      public double getSpeed() {
         return Math.sqrt(this.entity.field_70159_w * this.entity.field_70159_w + this.entity.field_70179_y * this.entity.field_70179_y);
      }

      public float getPrevYaw() {
         return this.entity.field_70126_B;
      }

      public float getHealth() {
         return this.isLiving ? ((EntityLivingBase)this.entity).func_110143_aJ() : -1.0F;
      }

      public void setPrevYaw(float f) {
         this.entity.field_70126_B = f;
      }

      public int getMaxHurtTime() {
         return this.isLiving ? ((EntityLivingBase)this.entity).field_70738_aO : -1;
      }

      public boolean isCollided() {
         return this.entity.field_70132_H;
      }

      public String getUUID() {
         return this.entity.func_110124_au().toString();
      }

      public float getPrevPitch() {
         return this.entity.field_70127_C;
      }

      public boolean isInLava() {
         return this.entity.func_180799_ab();
      }

      public List<Object[]> getPotionEffects() {
         if (!this.isLiving) {
            return null;
         }

         ArrayList<Object[]> arrayList = new ArrayList<>();

         for (PotionEffect potionEffect : ((EntityLivingBase)this.entity).func_70651_bq()) {
            arrayList.add(new Object[]{potionEffect.func_76456_a(), potionEffect.func_76453_d(), potionEffect.func_76458_c(), potionEffect.func_76459_b()});
         }

         return arrayList;
      }

      public ScriptDefaults.NetworkPlayer getNetworkPlayer() {
         return ScriptDefaults.NetworkPlayer.of(Defaults.mc.func_147114_u().func_175102_a(this.entity.func_110124_au()));
      }

      public boolean isCollidedHorizontally() {
         return this.entity.field_70123_F;
      }

      protected Entity(net.minecraft.entity.Entity entity) {
         this.entity = entity;
         this.type = entity.getClass().getSimpleName();
         this.entityId = entity.func_145782_y();
         this.isLiving = entity instanceof EntityLivingBase;
         if (this.isLiving && (this.isPlayer = entity instanceof EntityPlayer)) {
            this.isUser = entity.func_110124_au().equals(Defaults.mc.field_71439_g.func_110124_au());
         }
      }

      public float getMoveAttribute() {
         return this.isPlayer ? ((EntityPlayer)this.entity).func_70689_ay() : -1.0F;
      }

      public ScriptDefaults.Vec3 getPosition() {
         return new ScriptDefaults.Vec3(this.entity.field_70165_t, this.entity.field_70163_u, this.entity.field_70161_v);
      }

      public float getPitch() {
         return this.entity.field_70125_A;
      }

      public int getTicksExisted() {
         return this.entity.field_70173_aa;
      }

      public boolean isInLiquid() {
         return this.isInWater() || this.isInLava();
      }

      public boolean isSprinting() {
         return this.entity.func_70051_ag();
      }

      public boolean isInvisible() {
         return this.entity.func_82150_aj();
      }

      public void setPrevPitch(float f) {
         this.entity.field_70127_C = f;
      }

      public double getBPS() {
         if (!this.isLiving) {
            return 0.0;
         }

         double d = this.entity.field_70165_t - this.entity.field_70169_q;
         double d2 = this.entity.field_70161_v - this.entity.field_70166_s;
         return Math.sqrt(d * d + d2 * d2) * 20.0;
      }

      public float getMaxHealth() {
         return this.isLiving ? ((EntityLivingBase)this.entity).func_110138_aP() : -1.0F;
      }

      public boolean isDead() {
         return this.entity.field_70128_L || this.isLiving && ((EntityLivingBase)this.entity).field_70725_aQ > 0;
      }

      public boolean isConsuming() {
         return this.isPlayer && ScriptBridge.isConsuming((EntityPlayer)this.entity);
      }

      public ScriptDefaults.Vec3 getBlockPosition() {
         ScriptDefaults.Vec3 vec3 = this.getPosition();
         return new ScriptDefaults.Vec3(MathHelper.func_76128_c(vec3.x), MathHelper.func_76128_c(vec3.y + 0.5), MathHelper.func_76128_c(vec3.z));
      }

      @Override
      public String toString() {
         return "Entity(" + this.entityId + "," + this.type + "," + this.getName() + ")";
      }

      public boolean isOnLadder() {
         return this.isLiving && ((EntityLivingBase)this.entity).func_70617_f_();
      }

      public String getName() {
         return this.entity instanceof EntityItem
            ? ScriptUtil.stripNamespace(((EntityItem)this.entity).func_92059_d().func_77973_b().getRegistryName())
            : this.entity.func_70005_c_();
      }

      public float getHeight() {
         return this.entity.field_70131_O;
      }

      public boolean isOnEdge() {
         return ScriptBridge.isOnEdge(this.entity);
      }

      public float getEyeHeight() {
         return this.entity.func_70047_e();
      }

      static net.minecraft.entity.Entity access$300(ScriptDefaults.Entity entity) {
         return entity.entity;
      }

      static HashMap access$100() {
         return cacheMap;
      }

      public boolean isSwinging() {
         return this.isLiving && ((EntityLivingBase)this.entity).field_82175_bq;
      }

      public int getHurtTime() {
         return this.isLiving ? ((EntityLivingBase)this.entity).field_70737_aN : -1;
      }

      public ScriptDefaults.Vec3 getLastPosition() {
         return new ScriptDefaults.Vec3(this.entity.field_70142_S, this.entity.field_70137_T, this.entity.field_70136_U);
      }

      public boolean isHoldingBlock() {
         return this.isLiving
            && ((EntityLivingBase)this.entity).func_70694_bm() != null
            && ((EntityLivingBase)this.entity).func_70694_bm().func_77973_b() instanceof ItemBlock;
      }

      public boolean isHoldingSword() {
         return this.isLiving
            && ((EntityLivingBase)this.entity).func_70694_bm() != null
            && ((EntityLivingBase)this.entity).func_70694_bm().func_77973_b() instanceof ItemSword;
      }

      public boolean isUsingItem() {
         return this.isPlayer && ((EntityPlayer)this.entity).func_71039_bw();
      }

      public void setPosition(ScriptDefaults.Vec3 vec3) {
         this.setPosition(vec3.x, vec3.y, vec3.z);
      }

      public int getSwingProgress() {
         return this.isLiving ? ((EntityLivingBase)this.entity).field_110158_av : -1;
      }

      public float getFallDistance() {
         return this.entity.field_70143_R;
      }

      public float getAbsorption() {
         return this.isLiving ? ((EntityLivingBase)this.entity).func_110139_bj() : -1.0F;
      }

      public boolean isCollidedVertically() {
         return this.entity.field_70124_G;
      }

      public float getYaw() {
         return this.entity.field_70177_z;
      }

      public boolean isSneaking() {
         return this.entity.func_70093_af();
      }

      public boolean onGround() {
         return this.entity.field_70122_E;
      }

      public double distanceToGround() {
         return ScriptBridge.distanceToGround(this.entity);
      }

      protected static ScriptDefaults.Entity of(net.minecraft.entity.Entity entity) {
         if (entity == null) {
            return null;
         }

         int n = entity.func_145782_y() + System.identityHashCode(entity);
         ScriptDefaults.Entity entity2 = cacheMap.get(n);
         if (entity2 == null) {
            entity2 = new ScriptDefaults.Entity(entity);
            cacheMap.put(n, entity2);
         }

         return entity2;
      }

      public ScriptDefaults.ItemStack getArmorInSlot(int n) {
         return this.isPlayer && n >= 0 && n <= 3 ? ScriptDefaults.ItemStack.of(((EntityPlayer)this.entity).field_71071_by.field_70460_b[n]) : null;
      }

      public static ScriptDefaults.Entity protected_of(net.minecraft.entity.Entity entity) {
         return of(entity);
      }

      public boolean isInWater() {
         return this.entity.func_70090_H();
      }

      public float getWidth() {
         return this.entity.field_70130_N;
      }

      public void setPosition(double d, double d2, double d3) {
         this.entity.func_70107_b(d, d2, d3);
      }

      public String getFacing() {
         return this.entity.func_174811_aO().name();
      }

      public boolean isRiding() {
         return this.entity.func_70115_ae();
      }

      public boolean isBurning() {
         return this.entity.func_70027_ad();
      }

      public ScriptDefaults.ItemStack getHeldItem() {
         return this.isLiving ? ScriptDefaults.ItemStack.of(((EntityLivingBase)this.entity).func_70694_bm()) : null;
      }
   }

   public static class Image {
      BufferedImage bufferedImage;
      int width;
      private static HashMap<String, BufferedImage> imageCache = new HashMap<>();
      int textureId = -1;
      String url;
      int height;
      boolean cached;
      private static int f116867 = Integer.reverse(-953951931);
      private static int f116868 = -1566849823;
      private static int f116869 = -544228930;
      private static int f116870 = -544228930;
      private static int f116871 = 1594806630;
      private static int f116872 = Integer.reverse(-427069190);
      private static int f116873 = -1843179456;
      private static int f116874 = Integer.reverse(-2113223607);
      private static int f116875 = Integer.reverse(-332520627);
      private static int f116876 = -1295748041;
      private static int f116877 = 627273459;
      private static int f116878 = Integer.reverse(814299483);

      @Override
      public String toString() {
         return "Image(" + this.height + "," + this.width + "," + this.url + ")";
      }

      public float[] getDimensions() {
         int n = new ScaledResolution(Defaults.mc).func_78325_e();
         return new float[]{(float)this.width / n, (float)this.height / n};
      }

      public boolean isLoaded() {
         return this.bufferedImage != null;
      }

      private void lambda_new_0(String string, boolean bl) {
         BufferedImage bufferedImage = null;
         if (bufferedImage != null) {
            this.bufferedImage = bufferedImage;
            this.height = bufferedImage.getHeight();
            this.width = bufferedImage.getWidth();
            if (bl) {
               imageCache.put(string, bufferedImage);
            }
         }
      }

      public Image(String string, boolean bl) {
         this.url = string;
         this.cached = bl;
         BufferedImage bufferedImage = bl ? imageCache.get(string) : null;
         if (bufferedImage == null) {
            ScriptDefaults.client.async(() -> this.lambda_new_0(string, bl));
         } else {
            this.bufferedImage = bufferedImage;
            this.height = bufferedImage.getHeight();
            this.width = bufferedImage.getWidth();
         }
      }
   }

   public static class ItemStack {
      public int maxStackSize;
      protected net.minecraft.item.ItemStack itemStack;
      public int durability;
      public boolean isBlock;
      public String name;
      public int meta;
      public int maxDurability;
      public String displayName;
      public String type;
      public int stackSize;
      private static int f116887 = Integer.reverse(630267996);
      private static int f116888 = 973375910;
      private static int f116889 = Integer.reverse(-268023337);
      private static int f116890 = Integer.reverse(-268023337);
      private static int f116891 = -47120249;
      private static int f116892 = -47120250;
      private static int f116893 = Integer.reverse(-1931801695);
      private static int f116894 = Integer.reverse(215681953);

      public ItemStack(String string) {
         this((byte)0, new net.minecraft.item.ItemStack((Item)Item.field_150901_e.func_82594_a(new ResourceLocation("minecraft:" + string))));
      }

      protected ItemStack(byte by, net.minecraft.item.ItemStack itemStack) {
         if (itemStack != null) {
            this.itemStack = itemStack;
            Item item = itemStack.func_77973_b();
            this.type = item.getClass().getSimpleName();
            this.name = ScriptUtil.stripNamespace(item.getRegistryName());
            this.meta = itemStack.func_77960_j();
            this.displayName = itemStack.func_82833_r();
            this.stackSize = itemStack.field_77994_a;
            this.maxStackSize = itemStack.func_77976_d();
            this.maxDurability = itemStack.func_77958_k();
            this.durability = this.maxDurability - itemStack.func_77952_i();
            this.isBlock = item instanceof ItemBlock;
         }
      }

      public List<Object[]> getEnchantments() {
         Map<Integer, Integer> map = EnchantmentHelper.func_82781_a(this.itemStack);
         if (map.isEmpty()) {
            return null;
         }

         ArrayList<Object[]> arrayList = new ArrayList<>();

         for (Entry<Integer, Integer> entry : map.entrySet()) {
            Enchantment enchantment = Enchantment.func_180306_c(entry.getKey());
            String string = StatCollector.func_150826_b(enchantment.func_77320_a()).toLowerCase().replace(" ", "_");
            arrayList.add(new Object[]{string, entry.getValue()});
         }

         return arrayList;
      }

      protected static ScriptDefaults.ItemStack of(net.minecraft.item.ItemStack itemStack) {
         return itemStack == null ? null : new ScriptDefaults.ItemStack((byte)0, itemStack);
      }

      public List<String> getTooltip() {
         return this.itemStack.func_82840_a(Defaults.mc.field_71439_g, true);
      }

      @Override
      public String toString() {
         return "ItemStack(" + this.type + "," + this.name + ")";
      }
   }

   public static class Json {
      JsonElement json;
      private static int f116895 = -1551780823;
      private static int f116896 = Integer.reverse(338526661);
      private static int f116897 = Integer.reverse(280299935);
      private static int f116898 = Integer.reverse(280299935);
      private static int f116899 = Integer.reverse(1762640735);
      private static int f116900 = -87822185;
      private static int f116901 = Integer.reverse(890090817);
      private static int f116902 = -2102546260;

      public String string() {
         if (!this.exists()) {
            return "";
         }

         if (!this.json.isJsonArray()) {
            try {
               return this.json.getAsString();
            } catch (UnsupportedOperationException var2) {
            }
         }

         return this.json.toString();
      }

      public String get(String string, String string2) {
         String string3 = this.get(string);
         return string3.isEmpty() ? string2 : string3;
      }

      public boolean exists() {
         return this.json != null;
      }

      public Json(String string) {
         this.json = new JsonParser().parse(string);
      }

      public boolean equals(ScriptDefaults.Json json) {
         return json != null && (this.json == json.json || this.exists() && json.exists() && this.string().equals(json.string()));
      }

      public List<ScriptDefaults.Json> array(String string) {
         ArrayList<ScriptDefaults.Json> arrayList = new ArrayList<>();

         for (JsonElement jsonElement : string == null ? this.json.getAsJsonArray() : ((JsonObject)this.json).getAsJsonArray(string)) {
            arrayList.add(new ScriptDefaults.Json((byte)0, jsonElement));
         }

         return arrayList;
      }

      @Override
      public String toString() {
         return "Json()";
      }

      public List<ScriptDefaults.Json> array() {
         return this.array(null);
      }

      public ScriptDefaults.Json object() {
         return this.object(null);
      }

      private Json(byte by, JsonElement jsonElement) {
         this.json = jsonElement;
      }

      public String get(String string) {
         return ScriptUtil.jsonString((JsonObject)this.json, string);
      }

      public ScriptDefaults.Json object(String string) {
         return new ScriptDefaults.Json((byte)0, string == null ? this.json.getAsJsonObject() : ((JsonObject)this.json).getAsJsonObject(string));
      }

      public Map<String, ScriptDefaults.Json> map() {
         HashMap<String, ScriptDefaults.Json> hashMap = new HashMap<>();

         for (Entry entry : ((JsonObject)this.json).entrySet()) {
            hashMap.put((String)entry.getKey(), new ScriptDefaults.Json((byte)0, (JsonElement)entry.getValue()));
         }

         return hashMap;
      }
   }

   public static class NetworkPlayer {
      private NetworkPlayerInfo playerInfo;

      public String getCape() {
         return this.playerInfo.func_178861_h().func_110623_a();
      }

      public int getPing() {
         return this.playerInfo.func_178853_c();
      }

      public String getSkinData() {
         Property property = (Property)Iterables.getFirst(this.playerInfo.func_178845_a().getProperties().get("textures"), null);
         return property == null ? null : new String(Base64.getDecoder().decode(property.getValue().getBytes(StandardCharsets.UTF_8)));
      }

      public String getDisplayName() {
         return this.playerInfo.func_178845_a() == Defaults.mc.field_71439_g.func_146103_bH()
            ? Defaults.mc.field_71439_g.func_145748_c_().func_150260_c()
            : ScorePlayerTeam.func_96667_a(this.playerInfo.func_178850_i(), this.getName());
      }

      public String getName() {
         return this.playerInfo.func_178845_a().getName();
      }

      protected static ScriptDefaults.NetworkPlayer of(NetworkPlayerInfo networkPlayerInfo) {
         return networkPlayerInfo == null ? null : new ScriptDefaults.NetworkPlayer(networkPlayerInfo);
      }

      @Override
      public String toString() {
         return "NetworkPlayer(" + this.getName() + "," + this.getUUID() + ")";
      }

      public String getUUID() {
         return this.playerInfo.func_178845_a().getId().toString();
      }

      public NetworkPlayer(NetworkPlayerInfo networkPlayerInfo) {
         this.playerInfo = networkPlayerInfo;
      }
   }

   public static class PlayerState {
      public double x;
      public double z;
      public boolean isSneaking;
      public double y;
      public float yaw;
      public float pitch;
      public boolean isSprinting;
      public boolean onGround;
      private static int f116931 = Integer.reverse(1122765627);
      private static int f116932 = -590334142;
      private static int f116933 = Integer.reverse(1158956192);
      private static int f116934 = Integer.reverse(-988527456);
      private static int f116935 = 1513067017;
      private static int f116936 = Integer.reverse(-800459686);
      private static int f116937 = Integer.reverse(725109881);
      private static int f116938 = -1640882985;
      private static int f116939 = Integer.reverse(996128809);
      private static int f116940 = Integer.reverse(459257897);
      private static int f116941 = 2025885561;
      private static int f116942 = 2025885564;
      private static int f116943 = Integer.reverse(869389834);
      private static int f116944 = 1349225418;
      private static int f116945 = 1983652174;
      private static int f116946 = Integer.reverse(-1836827538);
      private static int f116947 = Integer.reverse(-1860592156);
      private static int f116948 = 666474625;
      private static int f116949 = -649113260;
      private static int f116950 = Integer.reverse(713749147);
      private static int f116951 = Integer.reverse(-1023288026);
      private static int f116952 = 1690009794;
      private static int f116953 = 256813511;
      private static int f116954 = Integer.reverse(-1550486800);
      private static int f116955 = Integer.reverse(-830925786);
      private static int f116956 = Integer.reverse(242816038);
      private static int f116957 = Integer.reverse(-1168474006);
      private static int f116958 = Integer.reverse(-1705344918);
      private static int f116959 = 112077363;
      private static int f116960 = 112077366;
      private static int f116961 = Integer.reverse(-625394924);
      private static int f116962 = 685546845;
      private static int f116963 = 1438524532;
      private static int f116964 = Integer.reverse(-836469334);

      public PlayerState(Object[] objectArray) {
         this.x = (Double)objectArray[0];
         this.y = (Double)objectArray[1];
         this.z = (Double)objectArray[2];
         this.yaw = (Float)objectArray[3];
         this.pitch = (Float)objectArray[4];
         this.onGround = (Boolean)objectArray[5];
         this.isSprinting = (Boolean)objectArray[6];
         this.isSneaking = (Boolean)objectArray[7];
      }

      public Object[] asArray() {
         return new Object[]{this.x, this.y, this.z, this.yaw, this.pitch, this.onGround, this.isSprinting, this.isSneaking};
      }

      public PlayerState(double d, double d2, double d3, float f, float f2, boolean bl, boolean bl2, boolean bl3) {
         this.x = d;
         this.y = d2;
         this.z = d3;
         this.yaw = f;
         this.pitch = f2;
         this.onGround = bl;
         this.isSprinting = bl2;
         this.isSneaking = bl3;
      }
   }

   public static class Request {
      String type;
      int readTimeout;
      String content;
      int connectTimeout;
      String userAgent;
      List<String[]> headerList;
      String url;
      private static int f117305 = 765560280;
      private static int f117306 = 765560282;
      private static int f117307 = Integer.reverse(-2030630131);
      private static int f117308 = Integer.reverse(-2030630131);
      private static int f117309 = 302111043;
      private static int f117310 = 302111042;
      private static int f117311 = Integer.reverse(-644946036);
      private static int f117312 = Integer.reverse(-644946036);
      private static int f117313 = 1689971600;
      private static int f117314 = Integer.reverse(-1982374618);
      private static int f117315 = -1722056765;
      private static int f117316 = -1722056766;
      private static int f117317 = 1347404943;
      private static int f117318 = Integer.reverse(-123473398);
      private static int f117319 = 620331379;
      private static int f117320 = Integer.reverse(1317117732);
      private static int f117321 = Integer.reverse(-1691748028);
      private static int f117322 = Integer.reverse(-1691748028);
      private static int f117323 = 1416324834;
      private static int f117324 = Integer.reverse(-949561814);
      private static int f117325 = Integer.reverse(-1411395874);
      private static int f117326 = 2071198677;
      private static int f117327 = 1586811953;
      private static int f117328 = Integer.reverse(1943328389);
      private static int f117329 = 1208294801;
      private static int f117330 = Integer.reverse(-1984389102);
      private static int f117331 = Integer.reverse(-1793631689);
      private static int f117332 = Integer.reverse(353851959);
      private static int f117333 = Integer.reverse(2065142630);
      private static int f117334 = Integer.reverse(1793037158);

      public void setContent(String string) {
         this.content = string;
      }

      public void setConnectTimeout(int n) {
         this.connectTimeout = n;
      }

      public void addHeader(String string, String string2) {
         if (this.headerList == null) {
            this.headerList = new ArrayList<>();
         }

         this.headerList.add(new String[]{string, string2});
      }

      @Override
      public String toString() {
         return "Request(" + this.type + "," + this.url + ")";
      }

      public void setReadTimeout(int n) {
         this.readTimeout = n;
      }

      public ScriptDefaults.Response fetch() {
         return null;
      }

      public void setUserAgent(String string) {
         this.userAgent = string;
      }

      public Request(String string, String string2) {
         switch (string = string.toUpperCase()) {
            default:
               string = "GET";
            case "GET":
            case "POST":
               this.type = string;
               this.url = string2;
               this.content = "";
               this.userAgent = "";
               this.readTimeout = 5000;
               this.connectTimeout = 5000;
         }
      }
   }

   public static class Response {
      String contents;
      int responseCode;

      public ScriptDefaults.Json json() {
         return this.contents == null ? null : new ScriptDefaults.Json(this.contents);
      }

      public Response(int n, String string) {
         this.responseCode = n;
         this.contents = string;
      }

      @Override
      public String toString() {
         return "Response(" + this.responseCode + ")";
      }

      public String string() {
         return this.contents;
      }

      public int code() {
         return this.responseCode;
      }
   }

   public static class S06 extends ScriptDefaults.SPacket {
      public int food;
      public float health;
      public float saturation;

      public S06(S06PacketUpdateHealth s06PacketUpdateHealth) {
         super(s06PacketUpdateHealth);
         this.health = s06PacketUpdateHealth.func_149332_c();
         this.saturation = s06PacketUpdateHealth.func_149331_e();
         this.food = s06PacketUpdateHealth.func_149330_d();
      }
   }

   public static class S08 extends ScriptDefaults.SPacket {
      public float yaw;
      public ScriptDefaults.Vec3 position;
      public float pitch;

      public S08(S08PacketPlayerPosLook s08PacketPlayerPosLook) {
         super(s08PacketPlayerPosLook);
         this.position = new ScriptDefaults.Vec3(
            s08PacketPlayerPosLook.func_148932_c(), s08PacketPlayerPosLook.func_148928_d(), s08PacketPlayerPosLook.func_148933_e()
         );
         this.yaw = s08PacketPlayerPosLook.func_148931_f();
         this.pitch = s08PacketPlayerPosLook.func_148930_g();
      }
   }

   public static class S09 extends ScriptDefaults.SPacket {
      public int slot;

      public S09(S09PacketHeldItemChange s09PacketHeldItemChange) {
         super(s09PacketHeldItemChange);
         this.slot = s09PacketHeldItemChange.func_149385_c();
      }
   }

   public static class S12 extends ScriptDefaults.SPacket {
      public ScriptDefaults.Vec3 motion;
      public int entityId;

      public S12(S12PacketEntityVelocity s12PacketEntityVelocity) {
         super(s12PacketEntityVelocity);
         this.entityId = s12PacketEntityVelocity.func_149412_c();
         this.motion = new ScriptDefaults.Vec3(
            s12PacketEntityVelocity.func_149411_d(), s12PacketEntityVelocity.func_149410_e(), s12PacketEntityVelocity.func_149409_f()
         );
      }
   }

   public static class S23 extends ScriptDefaults.SPacket {
      public ScriptDefaults.Block block;
      public ScriptDefaults.Vec3 position;

      public S23(S23PacketBlockChange s23PacketBlockChange) {
         super(s23PacketBlockChange);
         this.position = new ScriptDefaults.Vec3(s23PacketBlockChange.func_179827_b());
         this.block = new ScriptDefaults.Block(s23PacketBlockChange.func_180728_a());
      }
   }

   public static class S27 extends ScriptDefaults.SPacket {
      public float strength;
      public ScriptDefaults.Vec3 position;
      public ScriptDefaults.Vec3 motion;

      public S27(S27PacketExplosion s27PacketExplosion) {
         super(s27PacketExplosion);
         this.strength = s27PacketExplosion.func_149146_i();
         this.position = new ScriptDefaults.Vec3(s27PacketExplosion.func_149148_f(), s27PacketExplosion.func_149143_g(), s27PacketExplosion.func_149145_h());
         this.motion = new ScriptDefaults.Vec3(s27PacketExplosion.func_149149_c(), s27PacketExplosion.func_149144_d(), s27PacketExplosion.func_149147_e());
      }
   }

   public static class S29 extends ScriptDefaults.SPacket {
      public float volume;
      public ScriptDefaults.Vec3 position;
      public String sound;
      public float pitch;

      public S29(S29PacketSoundEffect s29PacketSoundEffect) {
         super(s29PacketSoundEffect);
         this.sound = s29PacketSoundEffect.func_149212_c();
         this.position = new ScriptDefaults.Vec3(
            s29PacketSoundEffect.func_149207_d(), s29PacketSoundEffect.func_149211_e(), s29PacketSoundEffect.func_149210_f()
         );
         this.volume = s29PacketSoundEffect.func_149208_g();
         this.pitch = s29PacketSoundEffect.func_149209_h();
      }
   }

   public static class S2A extends ScriptDefaults.SPacket {
      public String type;
      public int count;
      public float speed;
      public int[] args;
      public ScriptDefaults.Vec3 offset;
      public ScriptDefaults.Vec3 position;

      public S2A(S2APacketParticles s2APacketParticles) {
         super(s2APacketParticles);
         this.type = s2APacketParticles.func_179749_a() == null ? "null" : s2APacketParticles.func_179749_a().name();
         this.position = new ScriptDefaults.Vec3(s2APacketParticles.func_149220_d(), s2APacketParticles.func_149226_e(), s2APacketParticles.func_149225_f());
         this.offset = new ScriptDefaults.Vec3(s2APacketParticles.func_149221_g(), s2APacketParticles.func_149224_h(), s2APacketParticles.func_149223_i());
         this.speed = s2APacketParticles.func_149227_j();
         this.count = s2APacketParticles.func_149222_k();
         this.args = s2APacketParticles.func_179748_k();
      }
   }

   public static class S3E extends ScriptDefaults.SPacket {
      public String prefix;
      public int friendlyFlags;
      public int color;
      public String suffix;
      public String name;
      public Collection<String> playerList;
      public int action;
      public String nametagVisibility;
      public String displayName;

      public S3E(S3EPacketTeams s3EPacketTeams) {
         super(s3EPacketTeams);
         this.name = s3EPacketTeams.func_149312_c();
         this.displayName = s3EPacketTeams.func_149306_d();
         this.prefix = s3EPacketTeams.func_149311_e();
         this.suffix = s3EPacketTeams.func_149309_f();
         this.nametagVisibility = s3EPacketTeams.func_179814_i();
         this.playerList = s3EPacketTeams.func_149310_g();
         this.action = s3EPacketTeams.func_149307_h();
         this.friendlyFlags = s3EPacketTeams.func_149308_i();
         this.color = s3EPacketTeams.func_179813_h();
      }
   }

   public static class SPacket {
      public String name;
      protected Packet packet;

      public SPacket(Packet packet) {
         this.packet = packet;
         this.name = packet.getClass().getSimpleName();
      }

      @Override
      public String toString() {
         return "SPacket(" + this.name + ")";
      }
   }

   public static class TileEntity {
      public String name;
      public String type;
      private net.minecraft.tileentity.TileEntity tileEntity;
      private static int f117335 = -1074451646;
      private static int f117336 = -1074451641;
      private static int f117337 = -916252805;
      private static int f117338 = Integer.reverse(-555170157);
      private static int f117339 = 1353820259;
      private static int f117340 = 1353820258;
      private static int f117341 = 1806233307;
      private static int f117342 = Integer.reverse(-1686694442);
      private static int f117343 = -676009298;
      private static int f117344 = Integer.reverse(-1252577813);
      private static int f117345 = Integer.reverse(-2016322227);
      private static int f117346 = Integer.reverse(-942580403);
      private static int f117347 = -15733092;
      private static int f117348 = -15733089;

      public Object[] getSkullData() {
         if (this.tileEntity instanceof TileEntitySkull) {
            TileEntitySkull tileEntitySkull = (TileEntitySkull)this.tileEntity;
            Object[] objectArray = new Object[]{tileEntitySkull.func_145904_a(), tileEntitySkull.func_145906_b(), null, null, null};
            if (tileEntitySkull.func_152108_a() == null) {
               objectArray[3] = null;
               objectArray[2] = null;
            } else {
               objectArray[2] = tileEntitySkull.func_152108_a().getName();
               objectArray[3] = tileEntitySkull.func_152108_a().getId();
            }

            return objectArray;
         } else {
            return null;
         }
      }

      protected static ScriptDefaults.TileEntity of(net.minecraft.tileentity.TileEntity tileEntity) {
         return tileEntity == null ? null : new ScriptDefaults.TileEntity(tileEntity);
      }

      protected TileEntity(net.minecraft.tileentity.TileEntity tileEntity) {
         this.tileEntity = tileEntity;
         this.type = tileEntity.func_145838_q().getClass().getSimpleName();
         this.name = ScriptUtil.stripNamespace(tileEntity.func_145838_q().getRegistryName());
      }

      @Override
      public String toString() {
         return "TileEntity(" + this.type + "," + this.name + ")";
      }

      public ScriptDefaults.Vec3 getPosition() {
         BlockPos blockPos = this.tileEntity.func_174877_v();
         return new ScriptDefaults.Vec3(blockPos.func_177958_n(), blockPos.func_177956_o(), blockPos.func_177952_p());
      }
   }

   public static class Vec3 {
      public double z;
      public double y;
      public double x;
      private static int f117349 = -699739657;
      private static int f117350 = Integer.reverse(1871401579);
      private static int f117351 = 448635098;
      private static int f117352 = 448635098;
      private static int f117353 = 1795215860;
      private static int f117354 = Integer.reverse(-1349844778);
      private static int f117355 = 205083307;
      private static int f117356 = 205083307;
      private static int f117357 = Integer.reverse(-491689772);
      private static int f117358 = Integer.reverse(582052052);
      private static int f117359 = Integer.reverse(930342658);
      private static int f117360 = Integer.reverse(930342658);
      private static int f117361 = -1896901849;
      private static int f117362 = -1896901850;
      private static int f117363 = 2024417474;
      private static int f117364 = 2024417472;

      public ScriptDefaults.Vec3 translate(ScriptDefaults.Vec3 vec3) {
         return this.translate(vec3.x, vec3.y, vec3.z);
      }

      protected Vec3(net.minecraft.util.Vec3 vec3) {
         this(vec3.field_72450_a, vec3.field_72448_b, vec3.field_72449_c);
      }

      public double distanceTo(ScriptDefaults.Vec3 vec3) {
         return MathHelper.func_76133_a(this.distanceToSq(vec3));
      }

      public ScriptDefaults.Vec3 floor() {
         return new ScriptDefaults.Vec3(MathHelper.func_76128_c(this.x), MathHelper.func_76128_c(this.y), MathHelper.func_76128_c(this.z));
      }

      public Vec3(double d, double d2, double d3) {
         this.x = d;
         this.y = d2;
         this.z = d3;
      }

      public ScriptDefaults.Vec3 ceil() {
         return new ScriptDefaults.Vec3(MathHelper.func_76143_f(this.x), MathHelper.func_76143_f(this.y), MathHelper.func_76143_f(this.z));
      }

      public ScriptDefaults.Vec3 offset(ScriptDefaults.Vec3 vec3) {
         return this.offset(vec3.x, vec3.y, vec3.z);
      }

      @Override
      public String toString() {
         return "Vec3(" + this.x + "," + this.y + "," + this.z + ")";
      }

      public double distanceToSq(ScriptDefaults.Vec3 vec3) {
         double d = this.x - vec3.x;
         double d2 = this.y - vec3.y;
         double d3 = this.z - vec3.z;
         return d * d + d2 * d2 + d3 * d3;
      }

      public Vec3() {
      }

      protected Vec3(BlockPos blockPos) {
         this(blockPos.func_177958_n(), blockPos.func_177956_o(), blockPos.func_177952_p());
      }

      protected static BlockPos getBlockPos(ScriptDefaults.Vec3 vec3) {
         return new BlockPos(vec3.x, vec3.y, vec3.z);
      }

      public ScriptDefaults.Vec3 translate(double d, double d2, double d3) {
         this.x += d;
         this.y += d2;
         this.z += d3;
         return this;
      }

      @Override
      public boolean equals(Object object) {
         if (object == this) {
            return true;
         } else if (object != null && object.getClass() == ScriptDefaults.Vec3.class) {
            ScriptDefaults.Vec3 vec3 = (ScriptDefaults.Vec3)object;
            return vec3.x == this.x && vec3.y == this.y && vec3.z == this.z;
         } else {
            return false;
         }
      }

      public ScriptDefaults.Vec3 offset(double d, double d2, double d3) {
         return new ScriptDefaults.Vec3(this.x + d, this.y + d2, this.z + d3);
      }

      @Override
      public int hashCode() {
         return Objects.hash(this.x, this.y, this.z);
      }

      protected static net.minecraft.util.Vec3 getVec3(ScriptDefaults.Vec3 vec3) {
         return new net.minecraft.util.Vec3(vec3.x, vec3.y, vec3.z);
      }

      public ScriptDefaults.Vec3 inverse() {
         return new ScriptDefaults.Vec3(-this.x, -this.y, -this.z);
      }
   }

   public static class bridge {
      private static Map<String, Object> dataMap = new HashMap<>();

      public static Object get(String string) {
         return dataMap.get(string);
      }

      public static void add(String string, Object object) {
         dataMap.put(string, object);
      }

      public static boolean has(String string) {
         return dataMap.containsKey(string);
      }

      public static void add(String string) {
         add(string, null);
      }

      public static Object remove(String string) {
         return dataMap.remove(string);
      }

      public static void clear() {
         dataMap.clear();
      }
   }

   public static class client {
      private static int f116674 = Integer.reverse(1113760002);
      private static int f116675 = Integer.reverse(-1033723646);
      private static int f116676 = -200878840;
      private static int f116677 = Integer.reverse(279666735);
      private static int f116678 = 883345537;
      private static int f116679 = 883345537;
      private static int f116680 = 892306832;
      private static int f116681 = 892306835;
      private static int f116682 = 169100791;
      private static int f116683 = 169100791;
      private static int f116684 = 1865184764;
      private static int f116685 = 1865184765;
      private static int f116686 = 805250785;
      private static int f116687 = 805250787;
      private static int f116688 = 2116170146;
      private static int f116689 = Integer.reverse(-980663170);
      private static int f116690 = Integer.reverse(1768757121);
      private static int f116691 = Integer.reverse(1768757121);
      private static int f116692 = 144734017;
      private static int f116693 = Integer.reverse(1122895120);
      private static int f116694 = 975958778;
      private static int f116695 = Integer.reverse(1599067228);
      private static int f116696 = -741564981;
      private static int f116697 = -741564982;
      private static int f116698 = 958291761;
      private static int f116699 = 958291763;
      private static int f116700 = Integer.reverse(-254258160);
      private static int f116701 = Integer.reverse(-254258160);
      private static int f116702 = Integer.reverse(-178539782);
      private static int f116703 = 1598937774;
      private static int f116704 = Integer.reverse(-16468270);
      private static int f116705 = Integer.reverse(-16468270);
      private static int f116706 = Integer.reverse(-1620447591);
      private static int f116707 = Integer.reverse(-1620447591);
      private static int f116708 = Integer.reverse(-1474157944);
      private static int f116709 = 289686549;
      private static int f116710 = Integer.reverse(-1655460721);
      private static int f116711 = -248132935;
      private static int f116712 = Integer.reverse(687093207);
      private static int f116713 = -341037289;
      private static int f116714 = Integer.reverse(1867943668);
      private static int f116715 = 795962102;
      private static int f116716 = Integer.reverse(949751065);
      private static int f116717 = -1733281507;
      private static int f116718 = Integer.reverse(14830615);
      private static int f116719 = -399358206;
      private static long f116720 = Long.reverse(6213802362681529953L);
      private static long f116721 = Long.reverse(-1098998612140557803L);
      private static long f116722 = Long.reverse(-550685357508199915L);

      public static void setSneak(boolean bl) {
         Defaults.mc.field_71439_g.field_71158_b.field_78899_d = bl;
      }

      public static void attack(ScriptDefaults.Entity entity) {
         ScriptBridge.attack(ScriptDefaults.Entity.access$300(entity));
      }

      public static void setForward(float f) {
         Defaults.mc.field_71439_g.field_71158_b.field_78900_b = f;
      }

      public static int getFPS() {
         return Minecraft.func_175610_ah();
      }

      public static void sendPacketNoEvent(ScriptDefaults.CPacket cPacket) {
         ScriptBridge.sendPacketNoEvent(cPacket.packet);
      }

      public static void setStrafe(float f) {
         Defaults.mc.field_71439_g.field_71158_b.field_78902_a = f;
      }

      public static void removeFriend(String string) {
         ScriptBridge.removeFriend(string);
      }

      public static boolean isFlying() {
         return Defaults.mc.field_71439_g.field_71075_bZ.field_75100_b;
      }

      public static boolean isMoving() {
         return getForward() != 0.0F || getStrafe() != 0.0F;
      }

      public static Object[] raycastEntity(double d, float f, float f2) {
         net.minecraft.entity.Entity entity = null;
         MovingObjectPosition movingObjectPosition = Defaults.mc.field_71439_g.func_174822_a(d, 1.0F);
         net.minecraft.util.Vec3 vec3 = Defaults.mc.field_71439_g.func_174824_e(1.0F);
         net.minecraft.util.Vec3 vec32 = ScriptUtil.lookVec(f, f2);
         net.minecraft.util.Vec3 vec33 = vec3.func_72441_c(vec32.field_72450_a * d, vec32.field_72448_b * d, vec32.field_72449_c * d);
         net.minecraft.util.Vec3 vec34 = null;
         List list = Defaults.mc
            .field_71441_e
            .func_72839_b(
               Defaults.mc.func_175606_aa(),
               Defaults.mc
                  .func_175606_aa()
                  .func_174813_aQ()
                  .func_72321_a(vec32.field_72450_a * d, vec32.field_72448_b * d, vec32.field_72449_c * d)
                  .func_72314_b(1.0, 1.0, 1.0)
            );
         double d2 = d;

         for (int i = 0; i < list.size(); i++) {
            net.minecraft.entity.Entity entity2 = (net.minecraft.entity.Entity)list.get(i);
            if (entity2 instanceof EntityLivingBase && entity2.func_70067_L() && ((EntityLivingBase)entity2).field_70725_aQ == 0) {
               float f3 = entity2.func_70111_Y();
               AxisAlignedBB axisAlignedBB = entity2.func_174813_aQ().func_72314_b(f3, f3, f3);
               MovingObjectPosition movingObjectPosition2 = axisAlignedBB.func_72327_a(vec3, vec33);
               if (axisAlignedBB.func_72318_a(vec3)) {
                  if (0.0 < d2 || d2 == 0.0) {
                     entity = entity2;
                     vec34 = movingObjectPosition2 == null ? vec3 : movingObjectPosition2.field_72307_f;
                     d2 = 0.0;
                  }
               } else {
                  double d3;
                  if (movingObjectPosition2 != null && ((d3 = vec3.func_72438_d(movingObjectPosition2.field_72307_f)) < d2 || d2 == 0.0)) {
                     if (entity2 != Defaults.mc.func_175606_aa().field_70154_o || entity2.canRiderInteract()) {
                        entity = entity2;
                        vec34 = movingObjectPosition2.field_72307_f;
                        d2 = d3;
                     } else if (d2 == 0.0) {
                        entity = entity2;
                        vec34 = movingObjectPosition2.field_72307_f;
                     }
                  }
               }
            }
         }

         if (entity == null || !(d2 < d) && movingObjectPosition != null) {
            return null;
         }

         movingObjectPosition = new MovingObjectPosition(entity, vec34);
         ScriptDefaults.Vec3 vec35 = new ScriptDefaults.Vec3(
            movingObjectPosition.field_72307_f.field_72450_a - entity.field_70165_t,
            movingObjectPosition.field_72307_f.field_72448_b - entity.field_70163_u,
            movingObjectPosition.field_72307_f.field_72449_c - entity.field_70161_v
         );
         return new Object[]{new ScriptDefaults.Entity(movingObjectPosition.field_72308_g), vec35, vec3.func_72436_e(movingObjectPosition.field_72307_f)};
      }

      public static void processPacket(ScriptDefaults.SPacket sPacket) {
         try {
            sPacket.packet.func_148833_a(Defaults.mc.func_147114_u().func_147298_b().func_150729_e());
         } catch (Exception var2) {
         }
      }

      public static long getMaxMemory() {
         return Runtime.getRuntime().maxMemory();
      }

      public static boolean sleep(long l) {
         try {
            Thread.sleep(l);
            return true;
         } catch (InterruptedException interruptedException) {
            return false;
         }
      }

      public static boolean isFriend(String string) {
         return ScriptBridge.isFriend(string);
      }

      public static void log(Object object) {
         ScriptUtil.LOGGER.info(object);
      }

      public static void setTimer(double d) {
         ScriptBridge.setTimer(d);
      }

      public static boolean isJump() {
         return Defaults.mc.field_71439_g.field_71158_b.field_78901_c;
      }

      public static int[] getDisplaySize() {
         ScaledResolution scaledResolution = new ScaledResolution(Defaults.mc);
         return new int[]{scaledResolution.func_78326_a(), scaledResolution.func_78328_b(), scaledResolution.func_78325_e()};
      }

      public static float getForward() {
         return Defaults.mc.field_71439_g.field_71158_b.field_78900_b;
      }

      public static void setRenderArmPitch(float f) {
         Defaults.mc.field_71439_g.field_71155_g = Defaults.mc.field_71439_g.field_71164_i = f;
      }

      public static Object[] raycastEntity(double d) {
         return raycastEntity(d, Defaults.mc.field_71439_g.field_70177_z, Defaults.mc.field_71439_g.field_70125_A);
      }

      public static void jump() {
         Defaults.mc.field_71439_g.func_70664_aZ();
      }

      public static void swingReset() {
         swing();
         Defaults.mc.func_175597_ag().func_78444_b();
      }

      public static float getRenderArmPitch() {
         return Defaults.mc.field_71439_g.field_71155_g;
      }

      public static boolean allowFlying() {
         return Defaults.mc.field_71439_g.field_71075_bZ.field_75101_c;
      }

      public static void removeEnemy(String string) {
         ScriptBridge.removeEnemy(string);
      }

      public static void setMotion(double d, double d2, double d3) {
         Defaults.mc.field_71439_g.field_70159_w = d;
         Defaults.mc.field_71439_g.field_70181_x = d2;
         Defaults.mc.field_71439_g.field_70179_y = d3;
      }

      public static int getUID() {
         return ScriptBridge.getUID();
      }

      public static void playSound(String string, float f, float f2) {
         Defaults.mc.field_71439_g.func_85030_a(string, f, f2);
      }

      public static boolean allowEditing() {
         return Defaults.mc.field_71439_g.field_71075_bZ.field_75099_e;
      }

      public static void setMotion(ScriptDefaults.Vec3 vec3) {
         setMotion(vec3.x, vec3.y, vec3.z);
      }

      public static String getServerIP() {
         return !isSingleplayer() && Defaults.mc.func_147104_D() != null ? Defaults.mc.func_147104_D().field_78845_b : "";
      }

      public static ScriptDefaults.Entity getPlayer() {
         return ScriptDefaults.Entity.of(Defaults.mc.field_71439_g);
      }

      public static boolean isSingleplayer() {
         return Defaults.mc.func_71356_B();
      }

      public static long getFreeMemory() {
         return Runtime.getRuntime().freeMemory();
      }

      public static void addFriend(String string) {
         ScriptBridge.addFriend(string);
      }

      public static void setSpeed(double d) {
         ScriptBridge.setSpeed(d);
      }

      public static void setTabName(String string, String string2) {
         NetworkPlayerInfo networkPlayerInfo = Defaults.mc.func_147114_u().func_175104_a(string);
         if (networkPlayerInfo != null) {
            networkPlayerInfo.func_178859_a(string2 == null ? null : new ChatComponentText(ScriptDefaults.util.color(string2)));
         }
      }

      public static void setFlying(boolean bl) {
         Defaults.mc.field_71439_g.field_71075_bZ.field_75100_b = bl;
      }

      public static void sendPacket(ScriptDefaults.CPacket cPacket) {
         ScriptBridge.sendPacket(cPacket.packet);
      }

      public static long nanoTime() {
         return System.nanoTime();
      }

      public static boolean isSneak() {
         return Defaults.mc.field_71439_g.field_71158_b.field_78899_d;
      }

      public static Object[] raycastBlock(double d) {
         return raycastBlock(d, Defaults.mc.field_71439_g.field_70177_z, Defaults.mc.field_71439_g.field_70125_A);
      }

      public static void setJump(boolean bl) {
         Defaults.mc.field_71439_g.field_71158_b.field_78901_c = bl;
      }

      public static boolean canSeeEntity(ScriptDefaults.Entity entity) {
         return entity == null ? false : ScriptBridge.canSeeEntity(ScriptDefaults.Entity.access$300(entity));
      }

      public static boolean isEnemy(String string) {
         return ScriptBridge.isEnemy(string);
      }

      public static void pling() {
         ScriptBridge.pling();
      }

      public static void addEnemy(String string) {
         ScriptBridge.addEnemy(string);
      }

      public static long getTotalMemory() {
         return Runtime.getRuntime().totalMemory();
      }

      public static void multiplyMotion(double d) {
         Defaults.mc.field_71439_g.field_70159_w *= d;
         Defaults.mc.field_71439_g.field_70179_y *= d;
      }

      public static boolean runForgeCommand(String string) {
         return ClientCommandHandler.instance.func_71556_a(Defaults.mc.field_71439_g, "/" + string) != 0;
      }

      public static String getServerDirection(ScriptDefaults.PlayerState playerState) {
         return ScriptBridge.getServerDirection(playerState);
      }

      public static void setSpeedForward(double d) {
         ScriptBridge.setSpeedForward(d);
      }

      public static void swing() {
         Defaults.mc.field_71439_g.func_71038_i();
      }

      public static void dropItem(boolean bl) {
         Defaults.mc.field_71439_g.func_71040_bB(bl);
      }

      public static Object[] raycastBlock(double d, float f, float f2) {
         net.minecraft.util.Vec3 vec3 = Defaults.mc.field_71439_g.func_174824_e(1.0F);
         net.minecraft.util.Vec3 vec32 = ScriptUtil.lookVec(f, f2);
         net.minecraft.util.Vec3 vec33 = vec3.func_72441_c(vec32.field_72450_a * d, vec32.field_72448_b * d, vec32.field_72449_c * d);
         MovingObjectPosition movingObjectPosition = Defaults.mc.field_71441_e.func_147447_a(vec3, vec33, false, false, false);
         if (movingObjectPosition != null && movingObjectPosition.field_72313_a == MovingObjectType.BLOCK) {
            ScriptDefaults.Vec3 vec34 = new ScriptDefaults.Vec3(movingObjectPosition.func_178782_a());
            ScriptDefaults.Vec3 vec35 = new ScriptDefaults.Vec3(
               movingObjectPosition.field_72307_f.field_72450_a - vec34.x,
               movingObjectPosition.field_72307_f.field_72448_b - vec34.y,
               movingObjectPosition.field_72307_f.field_72449_c - vec34.z
            );
            return new Object[]{vec34, vec35, movingObjectPosition.field_178784_b.name()};
         } else {
            return null;
         }
      }

      public static boolean placeBlock(ScriptDefaults.Vec3 vec3, String string, ScriptDefaults.Vec3 vec32) {
         return Defaults.mc
            .field_71442_b
            .func_178890_a(
               Defaults.mc.field_71439_g,
               Defaults.mc.field_71441_e,
               Defaults.mc.field_71439_g.func_70694_bm(),
               ScriptDefaults.Vec3.getBlockPos(vec3),
               ScriptUtil.enumByName(EnumFacing.class, string),
               ScriptDefaults.Vec3.getVec3(vec32)
            );
      }

      public static void closeScreen() {
         String string = getScreen();
         if (string.contains("GuiRaven")) {
            Defaults.mc.func_147108_a(null);
         } else {
            Defaults.mc.field_71439_g.func_71053_j();
         }
      }

      public static float getStrafe() {
         return Defaults.mc.field_71439_g.field_71158_b.field_78902_a;
      }

      public static float[] getRotationsToEntity(ScriptDefaults.Entity entity) {
         return ScriptBridge.getRotationsToEntity(ScriptDefaults.Entity.access$300(entity));
      }

      public static ScriptDefaults.Vec3 getMotion() {
         return new ScriptDefaults.Vec3(
            Defaults.mc.field_71439_g.field_70159_w, Defaults.mc.field_71439_g.field_70181_x, Defaults.mc.field_71439_g.field_70179_y
         );
      }

      public static String getUser() {
         return ScriptBridge.getUser();
      }

      public static void async(Runnable runnable) {
         if (ScriptDefaults.access$200() == null) {
            ScriptDefaults.access$202(Executors.newCachedThreadPool());
         }

         ScriptDefaults.access$200().execute(runnable);
      }

      public static float[] getRotationsToBlock(ScriptDefaults.Vec3 vec3, String string) {
         return ScriptBridge.getRotationsToBlock(ScriptDefaults.Vec3.getBlockPos(vec3), ScriptUtil.enumByName(EnumFacing.class, string));
      }

      public static int timeTag() {
         return (int)(time() % 10000L);
      }

      public static boolean isCreative() {
         return Defaults.mc.field_71439_g.field_71075_bZ.field_75098_d;
      }

      public static String debug(String string) {
         return ScriptBridge.debug(string);
      }

      public static void print(Object object) {
         ScriptBridge.sendMessageNoPrefix(object);
      }

      public static String getVersion() {
         return ScriptBridge.getVersion();
      }

      public static boolean isFacingDiagonal() {
         return ScriptBridge.isFacingDiagonal();
      }

      public static String getDirection() {
         return ScriptBridge.getDirection();
      }

      public static float[] getRotationsToBlock(ScriptDefaults.Vec3 vec3) {
         return getRotationsToBlock(vec3, null);
      }

      public static String getScreen() {
         return ScriptBridge.getScreen();
      }

      public static float[] getRotations(ScriptDefaults.Vec3 vec3) {
         return ScriptBridge.getRotationsToPos(vec3.x, vec3.y, vec3.z);
      }

      public static void chat(String string) {
         if (ScriptUtil.inGame()) {
            Defaults.mc.field_71439_g.func_71165_d(string);
         }
      }

      public static boolean isDiagonal() {
         return ScriptBridge.isDiagonal();
      }

      public static long time() {
         return System.currentTimeMillis();
      }

      public static boolean runRavenCommand(String string) {
         return ScriptBridge.runRavenCommand(string);
      }

      public static void removePotionEffect(int n) {
         Defaults.mc.field_71439_g.func_82170_o(n);
      }

      public static void setSprinting(boolean bl) {
         Defaults.mc.field_71439_g.func_70031_b(bl);
      }
   }

   public static class config {
      private static final long MAX_CONFIG_SIZE_BYTES = 1048576L;
      private static final String CONFIG_DIR = Defaults.mc.field_71412_D + File.separator + "keystrokes" + File.separator + "script_config.txt";
      private static final String SEPARATOR = ":";
      private static final String SEPARATOR_FULL = ": ";
      private static long f116723 = Long.reverse(3568871067943395422L);
      private static long f116724 = Long.reverse(-2384041556962749100L);
      private static long f116725 = Long.reverse(-2384050353055771308L);
      private static int f116726 = -601315730;
      private static int f116727 = Integer.reverse(1986335803);
      private static int f116728 = -1220750157;
      private static int f116729 = -1220750157;
      private static int f116730 = Integer.reverse(-1621148692);
      private static int f116731 = Integer.reverse(-1621148692);
      private static int f116732 = 1375058870;
      private static int f116733 = Integer.reverse(1843244938);
      private static int f116734 = Integer.reverse(861837665);
      private static int f116735 = Integer.reverse(861837665);
      private static long f116736 = Long.reverse(5389786712070301125L);
      private static long f116737 = Long.reverse(-805652760731725270L);
      private static long f116738 = Long.reverse(-805661556824747478L);
      private static int f116739 = 867679421;
      private static int f116740 = Integer.reverse(-1120014900);
      private static int f116741 = -1783350402;
      private static int f116742 = Integer.reverse(2128358825);
      private static int f116743 = 569031352;
      private static int f116744 = 569031353;
      private static int f116745 = Integer.reverse(971950108);
      private static int f116746 = Integer.reverse(971950108);
      private static int f116747 = Integer.reverse(1443082175);
      private static int f116748 = -34226069;
      private static int f116749 = -1976933156;
      private static int f116750 = Integer.reverse(992367697);

      public static String get(String string) {
         if (string != null && !string.isEmpty()) {
            try {
               ensureConfigFileExists();
               Path path = new File(CONFIG_DIR).toPath();
               if (Files.size(path) < (f116724 ^ f116725)) {
                  return Files.lines(path).filter(arg_0 -> lambda_get_0(string, arg_0)).findFirst().map(arg_0 -> lambda_get_1(string, arg_0)).orElse(null);
               }
            } catch (IOException var2) {
            }

            return null;
         } else {
            return null;
         }
      }

      private static boolean lambda_get_0(String string, String string2) {
         return string2.startsWith(string + ": ");
      }

      private static void ensureConfigFileExists() throws IOException {
         Path path = Paths.get(CONFIG_DIR);
         if (Files.notExists(path)) {
            Files.createDirectories(path.getParent());
            Files.createFile(path);
         }
      }

      private static String lambda_get_1(String string, String string2) {
         return string2.substring((string + ": ").length());
      }

      public static String getDirectory() {
         return CONFIG_DIR;
      }

      public static boolean set(String string, String string2) {
         if (string != null && !string.isEmpty()) {
            string = string.replace(":", "");
            String string3 = string + ": " + string2;

            try {
               ensureConfigFileExists();
               Path path = new File(CONFIG_DIR).toPath();
               if (Files.size(path) < (f116737 ^ f116738)) {
                  ArrayList<String> arrayList = new ArrayList<>(Files.readAllLines(path));
                  int n = 0;

                  for (int i = 0; i < arrayList.size(); i++) {
                     String string4 = arrayList.get(i);
                     if (string4.startsWith(string + ": ")) {
                        arrayList.set(i, string3);
                        n = 1;
                        break;
                     }
                  }

                  if (n == 0) {
                     arrayList.add(string3);
                  }

                  Files.write(path, arrayList);
                  return true;
               }
            } catch (IOException var8) {
            }

            return false;
         } else {
            return false;
         }
      }
   }

   public static class gl {
      private static int f116817 = -1130693163;
      private static int f116818 = -1130693164;
      private static int f116819 = Integer.reverse(-1311862102);
      private static int f116820 = Integer.reverse(-1311862102);
      private static int f116821 = 1637576286;
      private static int f116822 = 1637609015;
      private static int f116823 = 1541535192;
      private static int f116824 = 1541535168;
      private static int f116825 = 1453324938;
      private static int f116826 = Integer.reverse(-1369441942);
      private static float f116827 = Float.intBitsToFloat(Integer.reverse(65218));
      private static int f116828 = -1008253512;
      private static int f116829 = -1008253528;
      private static int f116830 = Integer.reverse(1154968307);
      private static int f116831 = Integer.reverse(-1143510285);
      private static float f116832 = Float.intBitsToFloat(1132396544);
      private static int f116833 = 142721683;
      private static int f116834 = Integer.reverse(-649887472);
      private static int f116835 = Integer.reverse(-1911616057);
      private static int f116836 = -474943346;
      private static float f116837 = Float.intBitsToFloat(Integer.reverse(65218));
      private static int f116838 = -1206003483;
      private static int f116839 = Integer.reverse(1478211613);
      private static float f116840 = Float.intBitsToFloat(1132396544);
      private static float f116841 = Float.intBitsToFloat(Integer.reverse(65218));
      private static float f116842 = Float.intBitsToFloat(1132396544);
      private static float f116843 = Float.intBitsToFloat(1132396544);
      private static float f116844 = Float.intBitsToFloat(1132396544);
      private static int f116845 = -1381119149;
      private static int f116846 = Integer.reverse(651343285);
      private static int f116847 = -1019049279;
      private static int f116848 = -1019081994;
      private static int f116849 = Integer.reverse(156975835);
      private static int f116850 = -616377936;
      private static int f116851 = Integer.reverse(-1548555322);
      private static int f116852 = Integer.reverse(-1486689338);
      private static int f116853 = Integer.reverse(1996519555);
      private static int f116854 = Integer.reverse(-256870269);
      private static int f116855 = Integer.reverse(-1597008189);
      private static int f116856 = Integer.reverse(-535849277);
      private static int f116857 = -1275867524;
      private static int f116858 = Integer.reverse(-21770291);
      private static int f116859 = -746127181;
      private static int f116860 = Integer.reverse(1291903435);
      private static int f116861 = Integer.reverse(1800528399);
      private static int f116862 = Integer.reverse(1800528399);
      private static int f116863 = -531150421;
      private static int f116864 = Integer.reverse(1570957831);
      private static int f116865 = 1065246934;
      private static int f116866 = Integer.reverse(-482967812);

      public static boolean bindTexture(String string) {
         try {
            Defaults.mc.func_110434_K().func_110577_a(new ResourceLocation(string));
            return true;
         } catch (Exception exception) {
            return false;
         }
      }

      public static void polygonOffset(float f, float f2) {
         GL11.glPolygonOffset(f, f2);
      }

      public static void pop() {
         GlStateManager.func_179121_F();
      }

      public static void rotate(double d, double d2, double d3, double d4) {
         GlStateManager.func_179114_b((float)d, (float)d2, (float)d3, (float)d4);
      }

      public static void enableItemLighting(boolean bl) {
         if (bl) {
            RenderHelper.func_74520_c();
         } else {
            RenderHelper.func_74519_b();
         }
      }

      public static void scissor(int n, int n2, int n3, int n4) {
         GL11.glScissor(n, n2, n3, n4);
      }

      public static void resetColor() {
         color(1.0F, 1.0F, 1.0F, 1.0F);
      }

      public static void texCoord2(float f, float f2) {
         GL11.glTexCoord2f(f, f2);
      }

      public static void rotate(float f, float f2, float f3, float f4) {
         GlStateManager.func_179114_b(f, f2, f3, f4);
      }

      public static void push() {
         GlStateManager.func_179094_E();
      }

      public static void translate(float f, float f2, float f3) {
         GlStateManager.func_179109_b(f, f2, f3);
      }

      public static void texture2d(boolean bl) {
         if (bl) {
            GlStateManager.func_179098_w();
         } else {
            GlStateManager.func_179090_x();
         }
      }

      public static void normal(double d, double d2, double d3) {
         GL11.glNormal3d(d, d2, d3);
      }

      public static void disableItemLighting() {
         RenderHelper.func_74518_a();
      }

      public static int getBoundTexture() {
         return GL11.glGetInteger(32873);
      }

      public static void color(int n) {
         float f = (n >> 24 & 0xFF) / 255.0F;
         float f2 = (n >> 16 & 0xFF) / 255.0F;
         float f3 = (n >> 8 & 0xFF) / 255.0F;
         float f4 = (n & 0xFF) / 255.0F;
         color(f2, f3, f4, f);
      }

      public static void begin(int n) {
         GL11.glBegin(n);
      }

      public static void end() {
         GL11.glEnd();
      }

      public static void color(int n, int n2, int n3, int n4) {
         GlStateManager.func_179131_c(n / 255.0F, n2 / 255.0F, n3 / 255.0F, n4 / 255.0F);
      }

      public static void scale(double d, double d2, double d3) {
         GlStateManager.func_179139_a(d, d2, d3);
      }

      public static void vertex3(double d, double d2, double d3) {
         GL11.glVertex3d(d, d2, d3);
      }

      public static void polygonOffset(boolean bl) {
         if (bl) {
            GL11.glEnable(32823);
         } else {
            GL11.glDisable(32823);
         }
      }

      public static void alpha(boolean bl) {
         if (bl) {
            GlStateManager.func_179141_d();
         } else {
            GlStateManager.func_179118_c();
         }
      }

      public static void color(float f, float f2, float f3, float f4) {
         GlStateManager.func_179131_c(f, f2, f3, f4);
      }

      public static void scale(float f, float f2, float f3) {
         GlStateManager.func_179152_a(f, f2, f3);
      }

      public static void vertex2(double d, double d2) {
         GL11.glVertex2d(d, d2);
      }

      public static void lineSmooth(boolean bl) {
         if (bl) {
            enable(2848);
         } else {
            disable(2848);
         }
      }

      public static void lineWidth(double d) {
         GL11.glLineWidth((float)d);
      }

      public static void depthMask(boolean bl) {
         GlStateManager.func_179132_a(bl);
      }

      public static void normal(float f, float f2, float f3) {
         GL11.glNormal3f(f, f2, f3);
      }

      public static void depthFunc(int n) {
         GL11.glDepthFunc(n);
      }

      public static void bindTextureId(int n) {
         GL11.glBindTexture(3553, n);
      }

      public static void vertex2(float f, float f2) {
         GL11.glVertex2f(f, f2);
      }

      public static void enable(int n) {
         GL11.glEnable(n);
      }

      public static void translate(double d, double d2, double d3) {
         GlStateManager.func_179137_b(d, d2, d3);
      }

      public static void texCoord2(double d, double d2) {
         GL11.glTexCoord2d(d, d2);
      }

      public static void vertex3(float f, float f2, float f3) {
         GL11.glVertex3f(f, f2, f3);
      }

      public static void disable(int n) {
         GL11.glDisable(n);
      }

      public static void depth(boolean bl) {
         if (bl) {
            GlStateManager.func_179126_j();
         } else {
            GlStateManager.func_179097_i();
         }
      }

      public static void lighting(boolean bl) {
         if (bl) {
            GlStateManager.func_179145_e();
         } else {
            GlStateManager.func_179140_f();
         }
      }

      public static void cull(boolean bl) {
         if (bl) {
            GlStateManager.func_179089_o();
         } else {
            GlStateManager.func_179129_p();
         }
      }

      public static void blend(boolean bl) {
         if (bl) {
            GlStateManager.func_179147_l();
            GlStateManager.func_179120_a(770, 771, 1, 0);
         } else {
            GlStateManager.func_179084_k();
         }
      }

      public static void scissor(boolean bl) {
         if (bl) {
            GL11.glEnable(3089);
         } else {
            GL11.glDisable(3089);
         }
      }

      public static void lineWidth(float f) {
         GL11.glLineWidth(f);
      }

      public static void colorMask(boolean bl, boolean bl2, boolean bl3, boolean bl4) {
         GL11.glColorMask(bl, bl2, bl3, bl4);
      }

      public static void color(double d, double d2, double d3, double d4) {
         GlStateManager.func_179131_c((float)d, (float)d2, (float)d3, (float)d4);
      }
   }

   public static class inventory {
      private static int f116879 = Integer.reverse(1817099556);
      private static int f116880 = 616395323;
      private static int f116881 = Integer.reverse(1885954710);
      private static int f116882 = 1766233615;
      private static int f116883 = 1249285977;
      private static int f116884 = 1249285977;
      private static int f116885 = Integer.reverse(1180116769);
      private static int f116886 = -2065372574;

      public static int getSlot() {
         return Defaults.mc.field_71439_g.field_71071_by.field_70461_c;
      }

      public static void setSlot(int n) {
         Defaults.mc.field_71439_g.field_71071_by.field_70461_c = n;
      }

      public static String getChest() {
         return !(Defaults.mc.field_71439_g.field_71070_bA instanceof ContainerChest)
            ? ""
            : ((ContainerChest)Defaults.mc.field_71439_g.field_71070_bA).func_85151_d().func_70005_c_();
      }

      public static ScriptDefaults.ItemStack getStackInSlot(int n) {
         return ScriptDefaults.ItemStack.of(Defaults.mc.field_71439_g.field_71071_by.func_70301_a(n));
      }

      public static int getSize() {
         return Defaults.mc.field_71439_g.field_71071_by.func_70302_i_();
      }

      public static void open() {
         int n;
         int n2 = n = Defaults.mc.field_71474_y.field_151445_Q.func_151463_i();
         if (n == 0) {
            n2 = n;
            n = 13;
            Defaults.mc.field_71474_y.field_151445_Q.func_151462_b(13);
            KeyBinding.func_74508_b();
         }

         KeyBinding.func_74510_a(n, true);
         KeyBinding.func_74507_a(n);
         KeyBinding.func_74510_a(n, false);
         if (n2 != n) {
            Defaults.mc.field_71474_y.field_151445_Q.func_151462_b(n2);
            KeyBinding.func_74508_b();
         }
      }

      public static List<String> getBookContents() {
         return ScriptBridge.getBookContents();
      }

      public static int getChestSize() {
         return !(Defaults.mc.field_71439_g.field_71070_bA instanceof ContainerChest)
            ? 0
            : ((ContainerChest)Defaults.mc.field_71439_g.field_71070_bA).func_85151_d().func_70302_i_();
      }

      public static String getContainer() {
         return Defaults.mc.field_71439_g.field_71070_bA == null ? "" : Defaults.mc.field_71439_g.field_71070_bA.getClass().getSimpleName();
      }

      public static void click(int n, int n2, int n3) {
         ScriptBridge.guiClick(n, n2, n3);
      }

      public static ScriptDefaults.ItemStack getStackInChestSlot(int n) {
         return !(Defaults.mc.field_71439_g.field_71070_bA instanceof ContainerChest)
            ? null
            : ScriptDefaults.ItemStack.of(((ContainerChest)Defaults.mc.field_71439_g.field_71070_bA).func_85151_d().func_70301_a(n));
      }
   }

   public static class keybinds {
      private static HashMap<String, KeyBinding> keyMap = new HashMap<>();
      private static int f116903 = -762019354;
      private static int f116904 = Integer.reverse(1736517963);
      private static int f116905 = -1016302487;
      private static int f116906 = Integer.reverse(1775356220);
      private static int f116907 = Integer.reverse(1265022933);
      private static int f116908 = -1410505008;
      private static int f116909 = 579336586;
      private static int f116910 = Integer.reverse(1369432388);
      private static int f116911 = Integer.reverse(338161861);
      private static int f116912 = -1559239639;

      public static boolean isMouseDown(int n) {
         return Mouse.isButtonDown(n);
      }

      public static boolean isPressed(String string) {
         KeyBinding keyBinding = keyMap.get(string);
         return keyBinding != null ? keyBinding.func_151470_d() : false;
      }

      public static boolean isKeyDown(int n) {
         return Keyboard.isKeyDown(n);
      }

      public static int getKeycode(String string) {
         KeyBinding keyBinding = keyMap.get(string);
         return keyBinding != null ? keyBinding.func_151463_i() : -1;
      }

      public static void leftClick() {
         ScriptBridge.leftClick();
      }

      public static void rightClick() {
         ScriptBridge.rightClick();
      }

      public static int[] getMousePosition() {
         return new int[]{Mouse.getX(), Mouse.getY()};
      }

      public static void setPressed(String string, boolean bl) {
         KeyBinding keyBinding = keyMap.get(string);
         if (keyBinding != null) {
            KeyBinding.func_74510_a(keyBinding.func_151463_i(), bl);
            if (bl) {
               KeyBinding.func_74507_a(keyBinding.func_151463_i());
            }
         }
      }

      static HashMap access$000() {
         return keyMap;
      }
   }

   public static class modules {
      private static int f116913 = Integer.reverse(1526155430);
      private static int f116914 = Integer.reverse(452413606);
      private static int f116915 = Integer.reverse(-1268781368);
      private static int f116916 = 326629933;
      private static int f116917 = Integer.reverse(-23431187);
      private static int f116918 = Integer.reverse(1050310637);
      private static int f116919 = Integer.reverse(589904693);
      private static int f116920 = Integer.reverse(589904693);
      private static int f116921 = Integer.reverse(1769908760);
      private static int f116922 = 408256146;
      private static int f116923 = Integer.reverse(445941078);
      private static int f116924 = Integer.reverse(445941078);
      private static int f116925 = -1141604313;
      private static int f116926 = Integer.reverse(-469684259);
      private static int f116927 = -498540589;
      private static int f116928 = Integer.reverse(-872738233);
      private static int f116929 = 334395192;
      private static int f116930 = Integer.reverse(-1662093368);

      public static double getSliderMin(String string, String string2) {
         return (Double)getSliderData(string, string2, 2, 0);
      }

      public static ScriptDefaults.Entity getBacktrackTarget() {
         return ScriptDefaults.Entity.of(ScriptBridge.getBacktrackTarget());
      }

      public static float[] getBedAuraProgress() {
         return ScriptBridge.getBedAuraProgress();
      }

      public static double getSliderMax(String string, String string2) {
         return (Double)getSliderData(string, string2, 3, 0);
      }

      public static boolean isEnabled(String string) {
         return ScriptBridge.isEnabled(string);
      }

      public static void registerSlider(String string, String string2, double d, double d2, double d3, double d4) {
         ScriptBridge.registerSlider(string, string2, d, d2, d3, d4);
      }

      public static boolean isTowering() {
         return ScriptBridge.isTowering();
      }

      public static ScriptDefaults.Entity getLagRangeTarget() {
         return ScriptDefaults.Entity.of(ScriptBridge.getLagRangeTarget());
      }

      public static boolean isScaffolding() {
         return ScriptBridge.isScaffolding();
      }

      public static double getSliderInterval(String string, String string2) {
         return (Double)getSliderData(string, string2, 4, 0);
      }

      public static Map<String, Object> getSettings(String string) {
         return ScriptBridge.getSettings(string);
      }

      public static boolean isHidden(String string) {
         return ScriptBridge.isHidden(string);
      }

      public static ScriptDefaults.Vec3 getWhitelistedBedPos() {
         BlockPos blockPos = ScriptBridge.getWhitelistedBedPos();
         return blockPos == null ? null : new ScriptDefaults.Vec3(blockPos);
      }

      public static void setSlider(String string, String string2, double d) {
         ScriptBridge.setSlider(string, string2, d);
      }

      public static void disable(String string) {
         ScriptBridge.disable(string);
      }

      public static ScriptDefaults.Entity getAimAssistTarget() {
         return ScriptDefaults.Entity.of(ScriptBridge.getAimAssistTarget());
      }

      public static ScriptDefaults.Vec3 getBedAuraPosition() {
         BlockPos blockPos = ScriptBridge.getBedAuraPosition();
         return blockPos == null ? null : new ScriptDefaults.Vec3(blockPos);
      }

      private static Object getSliderData(String string, String string2, int n, Object object) {
         Object[] objectArray = ScriptBridge.getSlider(string, string2);
         return objectArray == null ? object : objectArray[n];
      }

      public static double getSlider(String string, String string2) {
         return (Double)getSliderData(string, string2, 0, 0);
      }

      public static void enable(String string) {
         ScriptBridge.enable(string);
      }

      public static Map<String, List<String>> getCategories() {
         return ScriptBridge.getCategories();
      }

      public static void setButton(String string, String string2, boolean bl) {
         ScriptBridge.setButton(string, string2, bl);
      }

      public static void registerSlider(String string, String string2, int n, String[] stringArray) {
         ScriptBridge.registerSlider(string, string2, n, stringArray);
      }

      public static String getSliderString(String string, String string2) {
         return (String)getSliderData(string, string2, 1, "");
      }

      public static void registerButton(String string, boolean bl) {
         ScriptBridge.registerButton(string, bl);
      }

      public static boolean getButton(String string, String string2) {
         return ScriptBridge.getButton(string, string2);
      }

      public static ScriptDefaults.Entity getKillAuraTarget() {
         return ScriptDefaults.Entity.of(ScriptBridge.getKillAuraTarget());
      }

      public static void registerDescription(String string) {
         ScriptBridge.registerDescription(string);
      }
   }

   public static class render {
      private static final FloatBuffer OBJECTCOORDS = GLAllocation.func_74529_h((int)(ScriptDefaults.render.f116971 ^ ScriptDefaults.render.f116972));
      private static final IntBuffer VIEWPORT = GLAllocation.func_74527_f((int)(ScriptDefaults.render.f116965 ^ ScriptDefaults.render.f116966));
      private static final FloatBuffer PROJECTION = GLAllocation.func_74529_h((int)(ScriptDefaults.render.f116969 ^ ScriptDefaults.render.f116970));
      private static final Frustum FRUSTUM = new Frustum();
      private static final FloatBuffer MODELVIEW = GLAllocation.func_74529_h((int)(ScriptDefaults.render.f116967 ^ ScriptDefaults.render.f116968));
      private static int f116965 = -1597585892;
      private static int f116966 = Integer.reverse(811819781);
      private static int f116967 = Integer.reverse(-179050314);
      private static int f116968 = 1830275775;
      private static int f116969 = Integer.reverse(-13486362);
      private static int f116970 = 1735150831;
      private static int f116971 = Integer.reverse(1993184291);
      private static int f116972 = Integer.reverse(-1228041181);
      private static double f116973 = Double.longBitsToDouble(Long.reverse(6456360425798344188L));
      private static double f116974 = Double.longBitsToDouble(Long.reverse(6456360425798344188L));
      private static double f116975 = Double.longBitsToDouble(Long.reverse(6456360425798344188L));
      private static int f116976 = 517300945;
      private static int f116977 = 517300691;
      private static int f116978 = Integer.reverse(-1517512326);
      private static int f116979 = Integer.reverse(1699518842);
      private static int f116980 = -910205609;
      private static int f116981 = -910207307;
      private static int f116982 = -1517101503;
      private static int f116983 = Integer.reverse(97208741);
      private static int f116984 = Integer.reverse(-423796220);
      private static int f116985 = 541505046;
      private static int f116986 = Integer.reverse(645379025);
      private static int f116987 = -1949438364;
      private static int f116988 = 163801704;
      private static int f116989 = 163801712;
      private static int f116990 = -787871285;
      private static int f116991 = Integer.reverse(747655307);
      private static float f116992 = Float.intBitsToFloat(Integer.reverse(65218));
      private static int f116993 = Integer.reverse(-790704807);
      private static int f116994 = Integer.reverse(-656487079);
      private static int f116995 = Integer.reverse(-1136837020);
      private static int f116996 = 645708994;
      private static float f116997 = Float.intBitsToFloat(1132396544);
      private static int f116998 = Integer.reverse(191731389);
      private static int f116999 = -1117145384;
      private static int f117000 = -1913023730;
      private static int f117001 = Integer.reverse(-1882611791);
      private static float f117002 = Float.intBitsToFloat(Integer.reverse(65218));
      private static int f117003 = 394948527;
      private static int f117004 = 394948432;
      private static float f117005 = Float.intBitsToFloat(Integer.reverse(65218));
      private static int f117006 = 463830492;
      private static int f117007 = 463828732;
      private static int f117008 = Integer.reverse(-2108636312);
      private static int f117009 = 381878625;
      private static float f117010 = Float.intBitsToFloat(Integer.reverse(1977779836));
      private static int f117011 = Integer.reverse(-730114470);
      private static int f117012 = 1516950474;
      private static int f117013 = -1818388484;
      private static int f117014 = Integer.reverse(-1321616951);
      private static int f117015 = -1801287082;
      private static int f117016 = Integer.reverse(-363772631);
      private static int f117017 = 347541969;
      private static int f117018 = Integer.reverse(-866587352);
      private static int f117019 = -789365847;
      private static int f117020 = -789365842;
      private static int f117021 = -986151191;
      private static int f117022 = Integer.reverse(2002853027);
      private static int f117023 = -536392707;
      private static int f117024 = Integer.reverse(1607655431);
      private static int f117025 = Integer.reverse(-378509497);
      private static int f117026 = Integer.reverse(158361415);
      private static int f117027 = Integer.reverse(610230791);
      private static int f117028 = Integer.reverse(-1000381945);
      private static int f117029 = -1542843370;
      private static int f117030 = Integer.reverse(-2010623963);
      private static int f117031 = Integer.reverse(-1678071421);
      private static int f117032 = -1047175207;
      private static int f117033 = 1810259680;
      private static int f117034 = Integer.reverse(1203398614);
      private static int f117035 = Integer.reverse(-338891930);
      private static int f117036 = 1725378772;
      private static int f117037 = Integer.reverse(-379661746);
      private static int f117038 = 1917549206;
      private static int f117039 = Integer.reverse(-1421092895);
      private static int f117040 = -2014588203;
      private static int f117041 = 1627293545;
      private static int f117042 = 1627293561;
      private static int f117043 = 164464262;
      private static int f117044 = Integer.reverse(-1637764208);
      private static float f117045 = Float.intBitsToFloat(1132396544);
      private static int f117046 = 1827817733;
      private static int f117047 = 1827817741;
      private static int f117048 = 785488655;
      private static int f117049 = Integer.reverse(265915252);
      private static float f117050 = Float.intBitsToFloat(1132396544);
      private static int f117051 = -1970421672;
      private static int f117052 = Integer.reverse(-452742831);
      private static float f117053 = Float.intBitsToFloat(Integer.reverse(65218));
      private static double f117054 = Double.longBitsToDouble(Long.reverse(2044L));
      private static double f117055 = Double.longBitsToDouble(Long.reverse(2044L));
      private static double f117056 = Double.longBitsToDouble(Long.reverse(2044L));
      private static double f117057 = Double.longBitsToDouble(Long.reverse(2044L));
      private static int f117058 = -99745596;
      private static int f117059 = -99745597;
      private static int f117060 = 412591596;
      private static int f117061 = Integer.reverse(-1213863656);
      private static int f117062 = Integer.reverse(1921416620);
      private static int f117063 = 901669197;
      private static int f117064 = 1064695887;
      private static int f117065 = Integer.reverse(-367022340);
      private static int f117066 = -351803531;
      private static int f117067 = -351803510;
      private static float f117068 = Float.intBitsToFloat(Integer.reverse(65218));
      private static int f117069 = Integer.reverse(401786061);
      private static int f117070 = Integer.reverse(536003789);
      private static int f117071 = Integer.reverse(-150136451);
      private static int f117072 = -1097289712;
      private static float f117073 = Float.intBitsToFloat(Integer.reverse(65218));
      private static int f117074 = Integer.reverse(-571714969);
      private static int f117075 = -431343693;
      private static int f117076 = Integer.reverse(-2022345157);
      private static int f117077 = Integer.reverse(2020963899);
      private static float f117078 = Float.intBitsToFloat(1132396544);
      private static int f117079 = 167079850;
      private static int f117080 = Integer.reverse(-1426673776);
      private static float f117081 = Float.intBitsToFloat(Integer.reverse(65218));
      private static int f117082 = Integer.reverse(-563479400);
      private static int f117083 = Integer.reverse(1507458200);
      private static int f117084 = Integer.reverse(-381093480);
      private static int f117085 = Integer.reverse(-1365706344);
      private static int f117086 = Integer.reverse(-1351599637);
      private static int f117087 = Integer.reverse(-273663509);
      private static int f117088 = -928668955;
      private static int f117089 = Integer.reverse(1736811795);
      private static int f117090 = 1820716176;
      private static int f117091 = 1820714977;
      private static int f117092 = Integer.reverse(2078106177);
      private static int f117093 = -2109296386;
      private static int f117094 = 1077792522;
      private static int f117095 = Integer.reverse(1358150658);
      private static int f117096 = Integer.reverse(422837363);
      private static int f117097 = Integer.reverse(-1724646285);
      private static int f117098 = -2110322471;
      private static int f117099 = -2110322471;
      private static int f117100 = -987623381;
      private static int f117101 = Integer.reverse(-1811397469);
      private static double f117102 = Double.longBitsToDouble(Long.reverse(1780085320252168194L));
      private static double f117103 = Double.longBitsToDouble(Long.reverse(91650L));
      private static int f117104 = Integer.reverse(1030270443);
      private static int f117105 = -675998019;
      private static int f117106 = Integer.reverse(1954007738);
      private static int f117107 = 1565779214;
      private static int f117108 = Integer.reverse(-1978590547);
      private static int f117109 = -1252490464;
      private static int f117110 = 2013238970;
      private static int f117111 = 2013240664;
      private static int f117112 = Integer.reverse(-898497478);
      private static int f117113 = 1545618354;
      private static int f117114 = -383231239;
      private static int f117115 = Integer.reverse(-547744617);
      private static int f117116 = Integer.reverse(-1042378906);
      private static int f117117 = 1727101827;
      private static int f117118 = Integer.reverse(-2109484696);
      private static int f117119 = Integer.reverse(37998952);
      private static int f117120 = Integer.reverse(509916652);
      private static int f117121 = Integer.reverse(509916652);
      private static int f117122 = Integer.reverse(335104777);
      private static int f117123 = Integer.reverse(1982417673);
      private static int f117124 = Integer.reverse(1257121112);
      private static int f117125 = 446987509;
      private static int f117126 = -1254908623;
      private static int f117127 = -1254910317;
      private static int f117128 = -607755;
      private static int f117129 = -607755;
      private static int f117130 = Integer.reverse(-535534436);
      private static int f117131 = 958801926;
      private static int f117132 = Integer.reverse(297831933);
      private static int f117133 = Integer.reverse(1371573757);
      private static int f117134 = Integer.reverse(-1634871591);
      private static int f117135 = Integer.reverse(-2037524775);
      private static int f117136 = Integer.reverse(-1157938822);
      private static int f117137 = 1585635234;
      private static float f117138 = Float.intBitsToFloat(1132396544);
      private static int f117139 = Integer.reverse(538818469);
      private static int f117140 = Integer.reverse(673036197);
      private static int f117141 = Integer.reverse(1046498828);
      private static int f117142 = 812779139;
      private static float f117143 = Float.intBitsToFloat(1132396544);
      private static int f117144 = Integer.reverse(-894197475);
      private static int f117145 = -1199190693;
      private static int f117146 = Integer.reverse(1823611472);
      private static int f117147 = Integer.reverse(-1817044400);
      private static float f117148 = Float.intBitsToFloat(1132396544);
      private static int f117149 = 1509349323;
      private static int f117150 = Integer.reverse(753627034);
      private static float f117151 = Float.intBitsToFloat(Integer.reverse(65218));
      private static int f117152 = -432286699;
      private static int f117153 = -432285929;
      private static int f117154 = 1542603937;
      private static int f117155 = Integer.reverse(1172459482);
      private static int f117156 = -1205833595;
      private static int f117157 = -1205833596;
      private static int f117158 = -748819584;
      private static int f117159 = Integer.reverse(30915275);
      private static int f117160 = -267537893;
      private static int f117161 = -267537892;
      private static int f117162 = Integer.reverse(1595107304);
      private static int f117163 = 401000674;
      private static int f117164 = Integer.reverse(134753727);
      private static int f117165 = -38530833;
      private static float f117166 = Float.intBitsToFloat(1132396544);
      private static int f117167 = 1441937333;
      private static int f117168 = Integer.reverse(-1511239766);
      private static int f117169 = 732988868;
      private static int f117170 = 732988731;
      private static float f117171 = Float.intBitsToFloat(Integer.reverse(65218));
      private static int f117172 = 876334402;
      private static int f117173 = 876334410;
      private static int f117174 = 1110172347;
      private static int f117175 = Integer.reverse(575132738);
      private static float f117176 = Float.intBitsToFloat(Integer.reverse(65218));
      private static int f117177 = -1918950597;
      private static int f117178 = -1918950460;
      private static float f117179 = Float.intBitsToFloat(Integer.reverse(65218));
      private static int f117180 = Integer.reverse(1856357561);
      private static int f117181 = Integer.reverse(695583929);
      private static int f117182 = Integer.reverse(155659489);
      private static int f117183 = Integer.reverse(228011233);
      private static int f117184 = Integer.reverse(-1675895312);
      private static int f117185 = 263967560;
      private static int f117186 = 320487445;
      private static int f117187 = 320490996;
      private static int f117188 = -1915850762;
      private static int f117189 = -1915851532;
      private static int f117190 = Integer.reverse(-499127456);
      private static int f117191 = 114818884;
      private static int f117192 = -790696013;
      private static int f117193 = Integer.reverse(-1913160949);
      private static int f117194 = 1057438149;
      private static int f117195 = 1057436708;
      private static int f117196 = 163371759;
      private static int f117197 = Integer.reverse(2039168400);
      private static int f117198 = Integer.reverse(-957110823);
      private static int f117199 = Integer.reverse(-1037851175);
      private static int f117200 = Integer.reverse(-1678754626);
      private static int f117201 = Integer.reverse(-601867074);
      private static int f117202 = -1352252320;
      private static int f117203 = Integer.reverse(-102917878);
      private static int f117204 = Integer.reverse(-1429611128);
      private static int f117205 = 297508532;
      private static int f117206 = -1386751917;
      private static int f117207 = Integer.reverse(-904926539);
      private static int f117208 = Integer.reverse(-137458018);
      private static int f117209 = Integer.reverse(-139817314);
      private static int f117210 = -1355030506;
      private static int f117211 = Integer.reverse(-273163019);
      private static int f117212 = -2102450299;
      private static int f117213 = -2102456443;
      private static int f117214 = 1653146208;
      private static int f117215 = 1653154912;
      private static int f117216 = -1060376957;
      private static int f117217 = -1060376956;
      private static int f117218 = -1205330600;
      private static int f117219 = Integer.reverse(-440921059);
      private static int f117220 = Integer.reverse(-1589279613);
      private static int f117221 = -1054760326;
      private static int f117222 = -1985548199;
      private static int f117223 = -1985548122;
      private static int f117224 = 506484063;
      private static int f117225 = Integer.reverse(95030392);
      private static int f117226 = Integer.reverse(-1223625864);
      private static int f117227 = Integer.reverse(1209070456);
      private static int f117228 = 737848249;
      private static int f117229 = Integer.reverse(1658150868);
      private static int f117230 = Integer.reverse(1816995023);
      private static int f117231 = -215698743;
      private static int f117232 = Integer.reverse(-865714844);
      private static int f117233 = 649881292;
      private static int f117234 = Integer.reverse(958292930);
      private static int f117235 = 1137080419;
      private static int f117236 = 577779845;
      private static int f117237 = 577779834;
      private static int f117238 = Integer.reverse(780228939);
      private static int f117239 = Integer.reverse(-780052149);
      private static int f117240 = Integer.reverse(2051700043);
      private static int f117241 = -760327519;
      private static int f117242 = -239195574;
      private static int f117243 = Integer.reverse(-1386971761);
      private static int f117244 = Integer.reverse(-871762696);
      private static int f117245 = 523210956;
      private static int f117246 = Integer.reverse(-201588529);
      private static int f117247 = Integer.reverse(217841871);
      private static int f117248 = 1963171697;
      private static int f117249 = Integer.reverse(1912193198);
      private static double f117250 = Double.longBitsToDouble(Long.reverse(6456360425798343676L));
      private static int f117251 = Integer.reverse(-1810940817);
      private static int f117252 = Integer.reverse(-737198993);
      private static int f117253 = -2036948364;
      private static int f117254 = Integer.reverse(776300897);
      private static int f117255 = Integer.reverse(-2033524311);
      private static int f117256 = Integer.reverse(113959337);
      private static int f117257 = Integer.reverse(426993244);
      private static int f117258 = Integer.reverse(1504929372);
      private static int f117259 = 203685026;
      private static int f117260 = 203685793;
      private static int f117261 = -403605079;
      private static int f117262 = -403605080;
      private static int f117263 = -1832517717;
      private static int f117264 = Integer.reverse(-704666807);
      private static int f117265 = Integer.reverse(2045947941);
      private static int f117266 = Integer.reverse(1643294757);
      private static int f117267 = 1015225791;
      private static int f117268 = Integer.reverse(45662524);
      private static float f117269 = Float.intBitsToFloat(Integer.reverse(65218));
      private static int f117270 = 85302652;
      private static int f117271 = 85302636;
      private static int f117272 = Integer.reverse(512899884);
      private static int f117273 = Integer.reverse(-510510292);
      private static float f117274 = Float.intBitsToFloat(Integer.reverse(65218));
      private static int f117275 = 640090577;
      private static int f117276 = 640090585;
      private static int f117277 = Integer.reverse(-814515124);
      private static int f117278 = Integer.reverse(812874828);
      private static float f117279 = Float.intBitsToFloat(Integer.reverse(65218));
      private static int f117280 = 1246159706;
      private static int f117281 = Integer.reverse(-1513659822);
      private static float f117282 = Float.intBitsToFloat(1132396544);
      private static int f117283 = Integer.reverse(-1364368492);
      private static int f117284 = Integer.reverse(-377658476);
      private static int f117285 = -1841319715;
      private static int f117286 = Integer.reverse(-1075970999);
      private static int f117287 = Integer.reverse(-683778915);
      private static int f117288 = -1187350630;
      private static int f117289 = Integer.reverse(-1798708683);
      private static int f117290 = -1404592440;
      private static int f117291 = Integer.reverse(-1032413961);
      private static int f117292 = Integer.reverse(-2101961481);
      private static int f117293 = Integer.reverse(-1829753520);
      private static int f117294 = 179571786;
      private static int f117295 = 585808584;
      private static int f117296 = Integer.reverse(1398626116);
      private static int f117297 = Integer.reverse(-465492381);
      private static int f117298 = Integer.reverse(1676748387);
      private static int f117299 = Integer.reverse(-556396175);
      private static int f117300 = Integer.reverse(1342574961);
      private static int f117301 = -908710144;
      private static int f117302 = -908712928;
      private static int f117303 = Integer.reverse(-1064642718);
      private static int f117304 = 1189829345;

      public static int getFontWidth(String string) {
         return Defaults.mc.field_71466_p.func_78256_a(string);
      }

      public static void block(int n, int n2, int n3, int n4, boolean bl, boolean bl2) {
         ScriptBridge.renderBlock(n, n2, n3, n4, bl, bl2);
      }

      public static void line3D(ScriptDefaults.Vec3 vec3, ScriptDefaults.Vec3 vec32, float f, int n) {
         line3D(vec3.x, vec3.y, vec3.z, vec32.x, vec32.y, vec32.z, f, n);
      }

      public static void entity(ScriptDefaults.Entity entity, int n, float f, boolean bl, boolean bl2) {
         net.minecraft.entity.Entity entity2 = ScriptDefaults.Entity.access$300(entity);
         RenderManager renderManager = Defaults.mc.func_175598_ae();
         double d = entity2.field_70142_S;
         double d2 = entity2.field_70137_T;
         double d3 = entity2.field_70136_U;
         double d4 = d + (entity2.field_70165_t - d) * f - renderManager.field_78730_l;
         double d5 = d2 + (entity2.field_70163_u - d2) * f - renderManager.field_78731_m;
         double d6 = d3 + (entity2.field_70161_v - d3) * f - renderManager.field_78728_n;
         AxisAlignedBB axisAlignedBB = entity2.func_174813_aQ().func_72314_b(f116973, f116974, f116975);
         AxisAlignedBB axisAlignedBB2 = new AxisAlignedBB(
            axisAlignedBB.field_72340_a - entity2.field_70165_t + d4,
            axisAlignedBB.field_72338_b - entity2.field_70163_u + d5,
            axisAlignedBB.field_72339_c - entity2.field_70161_v + d6,
            axisAlignedBB.field_72336_d - entity2.field_70165_t + d4,
            axisAlignedBB.field_72337_e - entity2.field_70163_u + d5,
            axisAlignedBB.field_72334_f - entity2.field_70161_v + d6
         );
         GL11.glBlendFunc(770, 771);
         GL11.glEnable(3042);
         GL11.glDisable(3553);
         GL11.glDisable(2929);
         GL11.glDepthMask(false);
         float f2 = (n >> 24 & 0xFF) / 255.0F;
         float f3 = (n >> 16 & 0xFF) / 255.0F;
         float f4 = (n >> 8 & 0xFF) / 255.0F;
         float f5 = (n & 0xFF) / 255.0F;
         if (bl) {
            GlStateManager.func_179131_c(f3, f4, f5, f2);
            GL11.glEnable(2848);
            GL11.glLineWidth(2.0F);
            RenderGlobal.func_181561_a(axisAlignedBB2);
            GL11.glDisable(2848);
         }

         if (bl2) {
            drawBoundingBox(axisAlignedBB2, f3, f4, f5, 0.22F);
         }

         ScriptDefaults.gl.resetColor();
         GL11.glEnable(3553);
         GL11.glEnable(2929);
         GL11.glDepthMask(true);
         GL11.glDisable(3042);
      }

      private static void drawBoundingBox(AxisAlignedBB axisAlignedBB, float f, float f2, float f3, float f4) {
         Tessellator tessellator = Tessellator.func_178181_a();
         WorldRenderer worldRenderer = tessellator.func_178180_c();
         worldRenderer.func_181668_a(7, DefaultVertexFormats.field_181706_f);
         worldRenderer.func_181662_b(axisAlignedBB.field_72340_a, axisAlignedBB.field_72338_b, axisAlignedBB.field_72339_c)
            .func_181666_a(f, f2, f3, f4)
            .func_181675_d();
         worldRenderer.func_181662_b(axisAlignedBB.field_72340_a, axisAlignedBB.field_72337_e, axisAlignedBB.field_72339_c)
            .func_181666_a(f, f2, f3, f4)
            .func_181675_d();
         worldRenderer.func_181662_b(axisAlignedBB.field_72336_d, axisAlignedBB.field_72338_b, axisAlignedBB.field_72339_c)
            .func_181666_a(f, f2, f3, f4)
            .func_181675_d();
         worldRenderer.func_181662_b(axisAlignedBB.field_72336_d, axisAlignedBB.field_72337_e, axisAlignedBB.field_72339_c)
            .func_181666_a(f, f2, f3, f4)
            .func_181675_d();
         worldRenderer.func_181662_b(axisAlignedBB.field_72336_d, axisAlignedBB.field_72338_b, axisAlignedBB.field_72334_f)
            .func_181666_a(f, f2, f3, f4)
            .func_181675_d();
         worldRenderer.func_181662_b(axisAlignedBB.field_72336_d, axisAlignedBB.field_72337_e, axisAlignedBB.field_72334_f)
            .func_181666_a(f, f2, f3, f4)
            .func_181675_d();
         worldRenderer.func_181662_b(axisAlignedBB.field_72340_a, axisAlignedBB.field_72338_b, axisAlignedBB.field_72334_f)
            .func_181666_a(f, f2, f3, f4)
            .func_181675_d();
         worldRenderer.func_181662_b(axisAlignedBB.field_72340_a, axisAlignedBB.field_72337_e, axisAlignedBB.field_72334_f)
            .func_181666_a(f, f2, f3, f4)
            .func_181675_d();
         tessellator.func_78381_a();
         worldRenderer.func_181668_a(7, DefaultVertexFormats.field_181706_f);
         worldRenderer.func_181662_b(axisAlignedBB.field_72336_d, axisAlignedBB.field_72337_e, axisAlignedBB.field_72339_c)
            .func_181666_a(f, f2, f3, f4)
            .func_181675_d();
         worldRenderer.func_181662_b(axisAlignedBB.field_72336_d, axisAlignedBB.field_72338_b, axisAlignedBB.field_72339_c)
            .func_181666_a(f, f2, f3, f4)
            .func_181675_d();
         worldRenderer.func_181662_b(axisAlignedBB.field_72340_a, axisAlignedBB.field_72337_e, axisAlignedBB.field_72339_c)
            .func_181666_a(f, f2, f3, f4)
            .func_181675_d();
         worldRenderer.func_181662_b(axisAlignedBB.field_72340_a, axisAlignedBB.field_72338_b, axisAlignedBB.field_72339_c)
            .func_181666_a(f, f2, f3, f4)
            .func_181675_d();
         worldRenderer.func_181662_b(axisAlignedBB.field_72340_a, axisAlignedBB.field_72337_e, axisAlignedBB.field_72334_f)
            .func_181666_a(f, f2, f3, f4)
            .func_181675_d();
         worldRenderer.func_181662_b(axisAlignedBB.field_72340_a, axisAlignedBB.field_72338_b, axisAlignedBB.field_72334_f)
            .func_181666_a(f, f2, f3, f4)
            .func_181675_d();
         worldRenderer.func_181662_b(axisAlignedBB.field_72336_d, axisAlignedBB.field_72337_e, axisAlignedBB.field_72334_f)
            .func_181666_a(f, f2, f3, f4)
            .func_181675_d();
         worldRenderer.func_181662_b(axisAlignedBB.field_72336_d, axisAlignedBB.field_72338_b, axisAlignedBB.field_72334_f)
            .func_181666_a(f, f2, f3, f4)
            .func_181675_d();
         tessellator.func_78381_a();
         worldRenderer.func_181668_a(7, DefaultVertexFormats.field_181706_f);
         worldRenderer.func_181662_b(axisAlignedBB.field_72340_a, axisAlignedBB.field_72337_e, axisAlignedBB.field_72339_c)
            .func_181666_a(f, f2, f3, f4)
            .func_181675_d();
         worldRenderer.func_181662_b(axisAlignedBB.field_72336_d, axisAlignedBB.field_72337_e, axisAlignedBB.field_72339_c)
            .func_181666_a(f, f2, f3, f4)
            .func_181675_d();
         worldRenderer.func_181662_b(axisAlignedBB.field_72336_d, axisAlignedBB.field_72337_e, axisAlignedBB.field_72334_f)
            .func_181666_a(f, f2, f3, f4)
            .func_181675_d();
         worldRenderer.func_181662_b(axisAlignedBB.field_72340_a, axisAlignedBB.field_72337_e, axisAlignedBB.field_72334_f)
            .func_181666_a(f, f2, f3, f4)
            .func_181675_d();
         worldRenderer.func_181662_b(axisAlignedBB.field_72340_a, axisAlignedBB.field_72337_e, axisAlignedBB.field_72339_c)
            .func_181666_a(f, f2, f3, f4)
            .func_181675_d();
         worldRenderer.func_181662_b(axisAlignedBB.field_72340_a, axisAlignedBB.field_72337_e, axisAlignedBB.field_72334_f)
            .func_181666_a(f, f2, f3, f4)
            .func_181675_d();
         worldRenderer.func_181662_b(axisAlignedBB.field_72336_d, axisAlignedBB.field_72337_e, axisAlignedBB.field_72334_f)
            .func_181666_a(f, f2, f3, f4)
            .func_181675_d();
         worldRenderer.func_181662_b(axisAlignedBB.field_72336_d, axisAlignedBB.field_72337_e, axisAlignedBB.field_72339_c)
            .func_181666_a(f, f2, f3, f4)
            .func_181675_d();
         tessellator.func_78381_a();
         worldRenderer.func_181668_a(7, DefaultVertexFormats.field_181706_f);
         worldRenderer.func_181662_b(axisAlignedBB.field_72340_a, axisAlignedBB.field_72338_b, axisAlignedBB.field_72339_c)
            .func_181666_a(f, f2, f3, f4)
            .func_181675_d();
         worldRenderer.func_181662_b(axisAlignedBB.field_72336_d, axisAlignedBB.field_72338_b, axisAlignedBB.field_72339_c)
            .func_181666_a(f, f2, f3, f4)
            .func_181675_d();
         worldRenderer.func_181662_b(axisAlignedBB.field_72336_d, axisAlignedBB.field_72338_b, axisAlignedBB.field_72334_f)
            .func_181666_a(f, f2, f3, f4)
            .func_181675_d();
         worldRenderer.func_181662_b(axisAlignedBB.field_72340_a, axisAlignedBB.field_72338_b, axisAlignedBB.field_72334_f)
            .func_181666_a(f, f2, f3, f4)
            .func_181675_d();
         worldRenderer.func_181662_b(axisAlignedBB.field_72340_a, axisAlignedBB.field_72338_b, axisAlignedBB.field_72339_c)
            .func_181666_a(f, f2, f3, f4)
            .func_181675_d();
         worldRenderer.func_181662_b(axisAlignedBB.field_72340_a, axisAlignedBB.field_72338_b, axisAlignedBB.field_72334_f)
            .func_181666_a(f, f2, f3, f4)
            .func_181675_d();
         worldRenderer.func_181662_b(axisAlignedBB.field_72336_d, axisAlignedBB.field_72338_b, axisAlignedBB.field_72334_f)
            .func_181666_a(f, f2, f3, f4)
            .func_181675_d();
         worldRenderer.func_181662_b(axisAlignedBB.field_72336_d, axisAlignedBB.field_72338_b, axisAlignedBB.field_72339_c)
            .func_181666_a(f, f2, f3, f4)
            .func_181675_d();
         tessellator.func_78381_a();
         worldRenderer.func_181668_a(7, DefaultVertexFormats.field_181706_f);
         worldRenderer.func_181662_b(axisAlignedBB.field_72340_a, axisAlignedBB.field_72338_b, axisAlignedBB.field_72339_c)
            .func_181666_a(f, f2, f3, f4)
            .func_181675_d();
         worldRenderer.func_181662_b(axisAlignedBB.field_72340_a, axisAlignedBB.field_72337_e, axisAlignedBB.field_72339_c)
            .func_181666_a(f, f2, f3, f4)
            .func_181675_d();
         worldRenderer.func_181662_b(axisAlignedBB.field_72340_a, axisAlignedBB.field_72338_b, axisAlignedBB.field_72334_f)
            .func_181666_a(f, f2, f3, f4)
            .func_181675_d();
         worldRenderer.func_181662_b(axisAlignedBB.field_72340_a, axisAlignedBB.field_72337_e, axisAlignedBB.field_72334_f)
            .func_181666_a(f, f2, f3, f4)
            .func_181675_d();
         worldRenderer.func_181662_b(axisAlignedBB.field_72336_d, axisAlignedBB.field_72338_b, axisAlignedBB.field_72334_f)
            .func_181666_a(f, f2, f3, f4)
            .func_181675_d();
         worldRenderer.func_181662_b(axisAlignedBB.field_72336_d, axisAlignedBB.field_72337_e, axisAlignedBB.field_72334_f)
            .func_181666_a(f, f2, f3, f4)
            .func_181675_d();
         worldRenderer.func_181662_b(axisAlignedBB.field_72336_d, axisAlignedBB.field_72338_b, axisAlignedBB.field_72339_c)
            .func_181666_a(f, f2, f3, f4)
            .func_181675_d();
         worldRenderer.func_181662_b(axisAlignedBB.field_72336_d, axisAlignedBB.field_72337_e, axisAlignedBB.field_72339_c)
            .func_181666_a(f, f2, f3, f4)
            .func_181675_d();
         tessellator.func_78381_a();
         worldRenderer.func_181668_a(7, DefaultVertexFormats.field_181706_f);
         worldRenderer.func_181662_b(axisAlignedBB.field_72340_a, axisAlignedBB.field_72337_e, axisAlignedBB.field_72334_f)
            .func_181666_a(f, f2, f3, f4)
            .func_181675_d();
         worldRenderer.func_181662_b(axisAlignedBB.field_72340_a, axisAlignedBB.field_72338_b, axisAlignedBB.field_72334_f)
            .func_181666_a(f, f2, f3, f4)
            .func_181675_d();
         worldRenderer.func_181662_b(axisAlignedBB.field_72340_a, axisAlignedBB.field_72337_e, axisAlignedBB.field_72339_c)
            .func_181666_a(f, f2, f3, f4)
            .func_181675_d();
         worldRenderer.func_181662_b(axisAlignedBB.field_72340_a, axisAlignedBB.field_72338_b, axisAlignedBB.field_72339_c)
            .func_181666_a(f, f2, f3, f4)
            .func_181675_d();
         worldRenderer.func_181662_b(axisAlignedBB.field_72336_d, axisAlignedBB.field_72337_e, axisAlignedBB.field_72339_c)
            .func_181666_a(f, f2, f3, f4)
            .func_181675_d();
         worldRenderer.func_181662_b(axisAlignedBB.field_72336_d, axisAlignedBB.field_72338_b, axisAlignedBB.field_72339_c)
            .func_181666_a(f, f2, f3, f4)
            .func_181675_d();
         worldRenderer.func_181662_b(axisAlignedBB.field_72336_d, axisAlignedBB.field_72337_e, axisAlignedBB.field_72334_f)
            .func_181666_a(f, f2, f3, f4)
            .func_181675_d();
         worldRenderer.func_181662_b(axisAlignedBB.field_72336_d, axisAlignedBB.field_72338_b, axisAlignedBB.field_72334_f)
            .func_181666_a(f, f2, f3, f4)
            .func_181675_d();
         tessellator.func_78381_a();
      }

      public static boolean isInView(double d, double d2, double d3, double d4, double d5, double d6) {
         net.minecraft.entity.Entity entity = Defaults.mc.func_175606_aa();
         FRUSTUM.func_78547_a(entity.field_70165_t, entity.field_70163_u, entity.field_70161_v);
         return FRUSTUM.func_78548_b(d, d2, d3, d4, d5, d6);
      }

      public static int getFontHeight() {
         return Defaults.mc.field_71466_p.field_78288_b;
      }

      public static void item(ScriptDefaults.ItemStack itemStack, float f, float f2, float f3) {
         Defaults.mc.field_71460_t.func_78478_c();
         if (f3 != 1.0F) {
            GlStateManager.func_179094_E();
            GlStateManager.func_179152_a(f3, f3, f3);
         }

         ScriptBridge.renderItem(itemStack.itemStack, f / f3, f2 / f3);
         if (f3 != 1.0F) {
            GlStateManager.func_179152_a(1.0F, 1.0F, 1.0F);
            GlStateManager.func_179121_F();
         }
      }

      public static void draw3DPolygon(ScriptDefaults.Vec3 vec3, double d, int n, double d2, int n2) {
         draw3DPolygon(vec3.x, vec3.y, vec3.z, d, n, d2, n2);
      }

      public static void drawBeam(double d, double d2, double d3, double d4, double d5, int n, float f) {
         RenderManager renderManager = Defaults.mc.func_175598_ae();
         d -= renderManager.field_78730_l;
         d2 -= renderManager.field_78731_m;
         d3 -= renderManager.field_78728_n;
         Tessellator tessellator = Tessellator.func_178181_a();
         WorldRenderer worldRenderer = tessellator.func_178180_c();
         GlStateManager.func_179090_x();
         GlStateManager.func_179147_l();
         GlStateManager.func_179129_p();
         GlStateManager.func_179132_a(false);
         GlStateManager.func_179120_a(770, 771, 1, 0);
         float f2 = (n >> 16 & 0xFF) / 255.0F;
         float f3 = (n >> 8 & 0xFF) / 255.0F;
         float f4 = (n & 0xFF) / 255.0F;
         double d6 = 0.0;
         double d7 = d4;
         double d8 = d + f117054 - d5;
         double d9 = d + f117055 + d5;
         double d10 = d3 + f117056 - d5;
         double d11 = d3 + f117057 + d5;
         worldRenderer.func_181668_a(7, DefaultVertexFormats.field_181706_f);
         worldRenderer.func_181662_b(d8, d2 + d7, d10).func_181666_a(f2, f3, f4, f).func_181675_d();
         worldRenderer.func_181662_b(d8, d2 + d6, d10).func_181666_a(f2, f3, f4, f).func_181675_d();
         worldRenderer.func_181662_b(d9, d2 + d6, d10).func_181666_a(f2, f3, f4, f).func_181675_d();
         worldRenderer.func_181662_b(d9, d2 + d7, d10).func_181666_a(f2, f3, f4, f).func_181675_d();
         worldRenderer.func_181662_b(d9, d2 + d7, d11).func_181666_a(f2, f3, f4, f).func_181675_d();
         worldRenderer.func_181662_b(d9, d2 + d6, d11).func_181666_a(f2, f3, f4, f).func_181675_d();
         worldRenderer.func_181662_b(d8, d2 + d6, d11).func_181666_a(f2, f3, f4, f).func_181675_d();
         worldRenderer.func_181662_b(d8, d2 + d7, d11).func_181666_a(f2, f3, f4, f).func_181675_d();
         worldRenderer.func_181662_b(d8, d2 + d7, d11).func_181666_a(f2, f3, f4, f).func_181675_d();
         worldRenderer.func_181662_b(d8, d2 + d6, d11).func_181666_a(f2, f3, f4, f).func_181675_d();
         worldRenderer.func_181662_b(d8, d2 + d6, d10).func_181666_a(f2, f3, f4, f).func_181675_d();
         worldRenderer.func_181662_b(d8, d2 + d7, d10).func_181666_a(f2, f3, f4, f).func_181675_d();
         worldRenderer.func_181662_b(d9, d2 + d7, d10).func_181666_a(f2, f3, f4, f).func_181675_d();
         worldRenderer.func_181662_b(d9, d2 + d6, d10).func_181666_a(f2, f3, f4, f).func_181675_d();
         worldRenderer.func_181662_b(d9, d2 + d6, d11).func_181666_a(f2, f3, f4, f).func_181675_d();
         worldRenderer.func_181662_b(d9, d2 + d7, d11).func_181666_a(f2, f3, f4, f).func_181675_d();
         tessellator.func_78381_a();
         GlStateManager.func_179132_a(true);
         GlStateManager.func_179089_o();
         GlStateManager.func_179084_k();
         GlStateManager.func_179098_w();
      }

      public static void draw3DPolygon(double d, double d2, double d3, double d4, int n, double d5, int n2) {
         if (n >= 3) {
            float f = (n2 >> 24 & 0xFF) / 255.0F;
            float f2 = (n2 >> 16 & 0xFF) / 255.0F;
            float f3 = (n2 >> 8 & 0xFF) / 255.0F;
            float f4 = (n2 & 0xFF) / 255.0F;
            GL11.glDisable(3553);
            GL11.glEnable(3042);
            GL11.glBlendFunc(770, 771);
            GL11.glDisable(2929);
            GL11.glEnable(2848);
            GL11.glDepthMask(false);
            GL11.glLineWidth((float)d5);
            GlStateManager.func_179131_c(f2, f3, f4, f);
            GL11.glBegin(1);

            for (int i = 0; i < n * 2; i++) {
               double d6 = f117102 * i / n + Math.toRadians(f117103);
               GL11.glVertex3d(d + Math.cos(d6) * d4, d2, d3 + Math.sin(d6) * d4);
            }

            GL11.glEnd();
            ScriptDefaults.gl.resetColor();
            GL11.glDepthMask(true);
            GL11.glDisable(2848);
            GL11.glEnable(2929);
            GL11.glDisable(3042);
            GL11.glEnable(3553);
         }
      }

      public static void block(ScriptDefaults.Vec3 vec3, int n, boolean bl, boolean bl2) {
         block(MathHelper.func_76128_c(vec3.x), MathHelper.func_76128_c(vec3.y), MathHelper.func_76128_c(vec3.z), n, bl, bl2);
      }

      public static ScriptDefaults.Vec3 worldToScreen(double d, double d2, double d3, int n, float f) {
         if (!ScriptReflection.failed) {
            try {
               RenderManager renderManager = Defaults.mc.func_175598_ae();
               d -= renderManager.field_78730_l;
               d2 -= renderManager.field_78731_m;
               d3 -= renderManager.field_78728_n;
               ScriptReflection.SETUP_CAMERA_TRANSFORM.get().invoke(Defaults.mc.field_71460_t, f, 0);
               GL11.glGetFloat(2982, MODELVIEW);
               GL11.glGetFloat(2983, PROJECTION);
               GL11.glGetInteger(2978, VIEWPORT);
               net.minecraft.util.Vec3 vec3 = null;
               if (Project.gluProject((float)d, (float)d2, (float)d3, MODELVIEW, PROJECTION, VIEWPORT, OBJECTCOORDS)) {
                  vec3 = new net.minecraft.util.Vec3(OBJECTCOORDS.get(0) / n, (Display.getHeight() - OBJECTCOORDS.get(1)) / n, OBJECTCOORDS.get(2));
               }

               Defaults.mc.field_71460_t.func_78478_c();
               if (vec3 != null) {
                  return new ScriptDefaults.Vec3(vec3);
               }
            } catch (IllegalAccessException | InvocationTargetException var10) {
            }
         }

         return null;
      }

      public static boolean isInView(ScriptDefaults.Entity entity) {
         net.minecraft.entity.Entity entity2 = Defaults.mc.func_175606_aa();
         FRUSTUM.func_78547_a(entity2.field_70165_t, entity2.field_70163_u, entity2.field_70161_v);
         return FRUSTUM.func_78546_a(ScriptDefaults.Entity.access$300(entity).func_174813_aQ());
      }

      public static void rect(float f, float f2, float f3, float f4, int n) {
         if (f < f3) {
            float f5 = f;
            f = f3;
            f3 = f5;
         }

         if (f2 < f4) {
            float f5 = f2;
            f2 = f4;
            f4 = f5;
         }

         float f5 = (n >> 24 & 0xFF) / 255.0F;
         float f6 = (n >> 16 & 0xFF) / 255.0F;
         float f7 = (n >> 8 & 0xFF) / 255.0F;
         float f8 = (n & 0xFF) / 255.0F;
         Tessellator tessellator = Tessellator.func_178181_a();
         WorldRenderer worldRenderer = tessellator.func_178180_c();
         GlStateManager.func_179147_l();
         GlStateManager.func_179090_x();
         GlStateManager.func_179120_a(770, 771, 1, 0);
         GlStateManager.func_179131_c(f6, f7, f8, f5);
         worldRenderer.func_181668_a(7, DefaultVertexFormats.field_181705_e);
         worldRenderer.func_181662_b(f, f4, 0.0).func_181675_d();
         worldRenderer.func_181662_b(f3, f4, 0.0).func_181675_d();
         worldRenderer.func_181662_b(f3, f2, 0.0).func_181675_d();
         worldRenderer.func_181662_b(f, f2, 0.0).func_181675_d();
         tessellator.func_78381_a();
         ScriptDefaults.gl.resetColor();
         GlStateManager.func_179098_w();
         GlStateManager.func_179084_k();
      }

      public static void tracer(ScriptDefaults.Vec3 vec3, float f, int n, float f2) {
         tracer(vec3.x, vec3.y, vec3.z, f, n, f2);
      }

      public static void tracer(double d, double d2, double d3, float f, int n, float f2) {
         line3D(
            Defaults.mc.field_71439_g.field_70165_t,
            Defaults.mc.field_71439_g.field_70163_u + Defaults.mc.field_71439_g.func_70047_e(),
            Defaults.mc.field_71439_g.field_70161_v,
            d,
            d2,
            d3,
            f,
            n
         );
      }

      public static ScriptDefaults.Vec3 getPosition() {
         return new ScriptDefaults.Vec3(
            Defaults.mc.func_175598_ae().field_78730_l, Defaults.mc.func_175598_ae().field_78731_m, Defaults.mc.func_175598_ae().field_78728_n
         );
      }

      public static void line3D(double d, double d2, double d3, double d4, double d5, double d6, float f, int n) {
         RenderManager renderManager = Defaults.mc.func_175598_ae();
         d4 -= renderManager.field_78730_l;
         d5 -= renderManager.field_78731_m;
         d6 -= renderManager.field_78728_n;
         float f2 = (n >> 24 & 0xFF) / 255.0F;
         float f3 = (n >> 16 & 0xFF) / 255.0F;
         float f4 = (n >> 8 & 0xFF) / 255.0F;
         float f5 = (n & 0xFF) / 255.0F;
         GL11.glEnable(3042);
         GL11.glEnable(2848);
         GL11.glDisable(2929);
         GL11.glDisable(3553);
         GL11.glBlendFunc(770, 771);
         GL11.glLineWidth(f);
         GlStateManager.func_179131_c(f3, f4, f5, f2);
         GL11.glBegin(2);
         GL11.glVertex3d(
            d - Defaults.mc.field_71439_g.field_70165_t, d2 - Defaults.mc.field_71439_g.field_70163_u, d3 - Defaults.mc.field_71439_g.field_70161_v
         );
         GL11.glVertex3d(d4, d5, d6);
         GL11.glEnd();
         ScriptDefaults.gl.resetColor();
         GL11.glEnable(3553);
         GL11.glEnable(2929);
         GL11.glDisable(2848);
         GL11.glDisable(3042);
      }

      public static void image(ScriptDefaults.Image image, float f, float f2, float f3, float f4) {
         if (image != null && image.isLoaded()) {
            if (image.textureId == -1) {
               DynamicTexture dynamicTexture = new DynamicTexture(image.bufferedImage);
               GL11.glTexParameteri(3553, 10240, 9728);
               dynamicTexture.func_110564_a();
               image.textureId = dynamicTexture.func_110552_b();
            }

            GlStateManager.func_179098_w();
            GlStateManager.func_179144_i(image.textureId);
            GlStateManager.func_179131_c(1.0F, 1.0F, 1.0F, 1.0F);
            GL11.glTexParameteri(3553, 10240, 9728);
            Tessellator tessellator = Tessellator.func_178181_a();
            WorldRenderer worldRenderer = tessellator.func_178180_c();
            worldRenderer.func_181668_a(7, DefaultVertexFormats.field_181709_i);
            worldRenderer.func_181662_b(f, f2 + f4, 0.0).func_181673_a(0.0, 1.0).func_181669_b(255, 255, 255, 255).func_181675_d();
            worldRenderer.func_181662_b(f + f3, f2 + f4, 0.0).func_181673_a(1.0, 1.0).func_181669_b(255, 255, 255, 255).func_181675_d();
            worldRenderer.func_181662_b(f + f3, f2, 0.0).func_181673_a(1.0, 0.0).func_181669_b(255, 255, 255, 255).func_181675_d();
            worldRenderer.func_181662_b(f, f2, 0.0).func_181673_a(0.0, 0.0).func_181669_b(255, 255, 255, 255).func_181675_d();
            tessellator.func_78381_a();
            ScriptDefaults.gl.resetColor();
         }
      }

      public static void entityGui(ScriptDefaults.Entity entity, int n, int n2, float f, float f2, int n3) {
         if (entity.isLiving) {
            GuiInventory.func_147046_a(n, n2, n3, f, f2, (EntityLivingBase)ScriptDefaults.Entity.access$300(entity));
         }
      }

      public static void roundedRect(float f, float f2, float f3, float f4, float f5, int n) {
         ScriptBridge.roundedRect(f, f2, f3, f4, f5, n);
      }

      public static void drawBeam(ScriptDefaults.Vec3 vec3, double d, double d2, int n, float f) {
         drawBeam(vec3.x, vec3.y, vec3.z, d, d2, n, f);
      }

      public static void tracer(ScriptDefaults.Entity entity, float f, int n, float f2) {
         net.minecraft.entity.Entity entity2 = ScriptDefaults.Entity.access$300(entity);
         double d = entity2.field_70142_S + (entity2.field_70165_t - entity2.field_70142_S) * f2;
         double d2 = entity2.func_70047_e() - f117250 + entity2.field_70137_T + (entity2.field_70163_u - entity2.field_70137_T) * f2;
         double d3 = entity2.field_70136_U + (entity2.field_70161_v - entity2.field_70136_U) * f2;
         tracer(d, d2, d3, f, n, f2);
      }

      public static double[] getRotations() {
         return new double[]{Defaults.mc.func_175598_ae().field_78735_i, Defaults.mc.func_175598_ae().field_78732_j};
      }

      public static void text(String string, float f, float f2, float f3, int n, boolean bl) {
         if (f3 != 1.0F) {
            GlStateManager.func_179094_E();
            GlStateManager.func_179152_a(f3, f3, f3);
         }

         GlStateManager.func_179147_l();
         GlStateManager.func_179120_a(770, 771, 1, 0);
         Defaults.mc.field_71466_p.func_175065_a(string, f / f3, f2 / f3, n, bl);
         GlStateManager.func_179084_k();
         if (f3 != 1.0F) {
            GlStateManager.func_179152_a(1.0F, 1.0F, 1.0F);
            GlStateManager.func_179121_F();
         }
      }

      public static void line2D(double d, double d2, double d3, double d4, float f, int n) {
         float f2 = (n >> 24 & 0xFF) / 255.0F;
         float f3 = (n >> 16 & 0xFF) / 255.0F;
         float f4 = (n >> 8 & 0xFF) / 255.0F;
         float f5 = (n & 0xFF) / 255.0F;
         GL11.glEnable(3042);
         GL11.glEnable(2848);
         GL11.glDisable(2929);
         GL11.glDisable(3553);
         GL11.glBlendFunc(770, 771);
         GL11.glLineWidth(f);
         GlStateManager.func_179131_c(f3, f4, f5, f2);
         GL11.glBegin(2);
         GL11.glVertex2d(d, d2);
         GL11.glVertex2d(d3, d4);
         GL11.glEnd();
         ScriptDefaults.gl.resetColor();
         GL11.glEnable(3553);
         GL11.glEnable(2929);
         GL11.glDisable(2848);
         GL11.glDisable(3042);
      }

      public static int getThemeRGB(String string) {
         return ScriptBridge.getThemeRGB(string);
      }

      public static ScriptDefaults.Vec3 worldToScreen(ScriptDefaults.Vec3 vec3, int n, float f) {
         return worldToScreen(vec3.x, vec3.y, vec3.z, n, f);
      }

      public static class bloom {
         public static void apply(int n, float f) {
            ScriptBridge.applyBloom(n, f);
         }

         public static void prepare() {
            ScriptBridge.prepareBloom();
         }
      }

      public static class blur {
         public static void prepare() {
            ScriptBridge.prepareBlur();
         }

         public static void apply(int n, float f) {
            ScriptBridge.applyBlur(n, f);
         }
      }
   }

   public static class util {
      public static String colorSymbol = "§";

      public static double round(double d, int n) {
         return ScriptUtil.round(d, n);
      }

      public static String encodeb64(String string) {
         try {
            return Base64.getEncoder().encodeToString(string.getBytes("UTF-8"));
         } catch (Exception exception) {
            return "";
         }
      }

      public static double randomDouble(double d, double d2) {
         return ScriptUtil.randomDouble(d, d2);
      }

      public static String decodeb64(String string) {
         try {
            byte[] byArray = Base64.getDecoder().decode(string);
            return new String(byArray, "UTF-8");
         } catch (Exception exception) {
            return "";
         }
      }

      public static String strip(String string) {
         return ScriptBridge.stripString(string);
      }

      public static int randomInt(int n, int n2) {
         return ScriptUtil.randomInt(n, n2);
      }

      public static String color(String string) {
         return string.replace("&", colorSymbol);
      }
   }

   public static class world {
      private static int f117365 = 93074749;
      private static int f117366 = Integer.reverse(1017917856);
      private static int f117367 = 1462755136;
      private static int f117368 = Integer.reverse(50066666);
      private static int f117369 = 200605309;
      private static int f117370 = Integer.reverse(1098960943);
      private static int f117371 = 1757428736;
      private static int f117372 = -1757428737;
      private static int f117373 = Integer.reverse(1664335211);
      private static int f117374 = Integer.reverse(-1664335212);
      private static int f117375 = Integer.reverse(1072020005);
      private static int f117376 = Integer.reverse(-1072020006);
      private static int f117377 = Integer.reverse(-2065436560);
      private static int f117378 = -235915042;
      private static int f117379 = -411454709;
      private static int f117380 = Integer.reverse(791830808);
      private static int f117381 = 220160395;
      private static int f117382 = -220160396;
      private static int f117383 = -1495031541;
      private static int f117384 = Integer.reverse(796539034);
      private static int f117385 = Integer.reverse(-1348419422);
      private static int f117386 = -1157826038;
      private static int f117387 = -1110129594;
      private static int f117388 = -1110129593;
      private static int f117389 = 857001987;
      private static int f117390 = 857001987;

      public static boolean isValidEntity(ScriptDefaults.Entity entity) {
         return exists() && entity != null && Defaults.mc.field_71441_e.func_73045_a(entity.entityId) != null;
      }

      public static String getSubtitleText() {
         try {
            int n = (Integer)ScriptReflection.TITLE_TIMER.get().get(Defaults.mc.field_71456_v);
            String string;
            if (n > 0 && (string = (String)ScriptReflection.TITLE.get().get(Defaults.mc.field_71456_v)) != null) {
               return string;
            }
         } catch (Exception var2) {
         }

         return "";
      }

      public static String getMode() {
         return ScriptBridge.getMode();
      }

      public static Map<String, List<String>> getTeams() {
         Scoreboard scoreboard = Defaults.mc.field_71441_e.func_96441_U();
         if (scoreboard == null) {
            return null;
         }

         HashMap<String, List<String>> hashMap = new HashMap<>();

         for (ScorePlayerTeam scorePlayerTeam : scoreboard.func_96525_g()) {
            Collection collection = scorePlayerTeam.func_96670_d();
            hashMap.put(scorePlayerTeam.func_96669_c(), new ArrayList<>(collection));
         }

         return hashMap;
      }

      public static List<ScriptDefaults.Entity> getEntities() {
         ArrayList<ScriptDefaults.Entity> arrayList = new ArrayList<>();

         for (net.minecraft.entity.Entity entity : Defaults.mc.field_71441_e.field_72996_f) {
            arrayList.add(ScriptDefaults.Entity.of(entity));
         }

         return arrayList;
      }

      public static List<ScriptDefaults.TileEntity> getTileEntities() {
         ArrayList<ScriptDefaults.TileEntity> arrayList = new ArrayList<>();

         for (net.minecraft.tileentity.TileEntity tileEntity : Defaults.mc.field_71441_e.field_147482_g) {
            arrayList.add(ScriptDefaults.TileEntity.of(tileEntity));
         }

         return arrayList;
      }

      public static ScriptDefaults.Block getBlockAt(ScriptDefaults.Vec3 vec3) {
         return getBlockAt(MathHelper.func_76128_c(vec3.x), MathHelper.func_76128_c(vec3.y), MathHelper.func_76128_c(vec3.z));
      }

      public static void clearTitleText() {
         Defaults.mc.field_71456_v.func_175178_a(null, null, -1, -1, -1);
      }

      public static String getTabFooter() {
         try {
            Object object = ScriptReflection.HEADER.get().get(Defaults.mc.field_71456_v.func_175181_h());
            if (object != null) {
               return ((IChatComponent)object).func_150260_c();
            }
         } catch (Exception var1) {
         }

         return "";
      }

      public static ScriptDefaults.Block getBlockAt(int n, int n2, int n3) {
         return new ScriptDefaults.Block(n, n2, n3);
      }

      public static List<ScriptDefaults.Entity> getPlayerEntities() {
         ArrayList<ScriptDefaults.Entity> arrayList = new ArrayList<>();

         for (EntityPlayer entityPlayer : Defaults.mc.field_71441_e.field_73010_i) {
            arrayList.add(ScriptDefaults.Entity.of(entityPlayer));
         }

         return arrayList;
      }

      public static List<String> getScoreboard() {
         return ScriptBridge.getSidebarLines();
      }

      public static void displayTitleText(String string, String string2, int n, int n2, int n3) {
         Defaults.mc.field_71456_v.func_175178_a(null, null, n, n2, n3);
         if (string2 != null && !string2.isEmpty()) {
            Defaults.mc.field_71456_v.func_175178_a(null, ScriptDefaults.util.color(string2), -1, -1, -1);
         }

         if (string != null && !string.isEmpty()) {
            Defaults.mc.field_71456_v.func_175178_a(ScriptDefaults.util.color(string), null, -1, -1, -1);
         }
      }

      public static ScriptDefaults.Entity getEntityById(int n) {
         return exists() ? ScriptDefaults.Entity.of(Defaults.mc.field_71441_e.func_73045_a(n)) : null;
      }

      public static boolean exists() {
         return Defaults.mc.field_71441_e != null;
      }

      public static String getTitleText() {
         try {
            int n = (Integer)ScriptReflection.TITLE_TIMER.get().get(Defaults.mc.field_71456_v);
            String string;
            if (n > 0 && (string = (String)ScriptReflection.SUBTITLE.get().get(Defaults.mc.field_71456_v)) != null) {
               return string;
            }
         } catch (Exception var2) {
         }

         return "";
      }

      public static List<ScriptDefaults.NetworkPlayer> getNetworkPlayers() {
         ArrayList<ScriptDefaults.NetworkPlayer> arrayList = new ArrayList<>();
         ArrayList<NetworkPlayerInfo> arrayList2 = new ArrayList<>(Defaults.mc.func_147114_u().func_175106_d());
         ScriptUtil.dedupe(arrayList2);

         for (NetworkPlayerInfo networkPlayerInfo : arrayList2) {
            arrayList.add(ScriptDefaults.NetworkPlayer.of(networkPlayerInfo));
         }

         return arrayList;
      }

      public static String getTabHeader() {
         try {
            Object object = ScriptReflection.FOOTER.get().get(Defaults.mc.field_71456_v.func_175181_h());
            if (object != null) {
               return ((IChatComponent)object).func_150260_c();
            }
         } catch (Exception var1) {
         }

         return "";
      }

      public static String getDimension() {
         return exists() ? Defaults.mc.field_71441_e.field_73011_w.func_80007_l() : null;
      }
   }
}
