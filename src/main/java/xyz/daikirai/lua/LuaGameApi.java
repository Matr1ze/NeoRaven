package xyz.daikirai.lua;

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.Container;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import org.luaj.vm2.LuaError;
import org.luaj.vm2.LuaTable;
import org.luaj.vm2.LuaValue;
import org.luaj.vm2.Varargs;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import xyz.daikirai.client.BotCheck;
import xyz.daikirai.client.Chat;
import xyz.daikirai.client.Friends;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Blur;
import xyz.daikirai.mixin.IMinecraft;
import xyz.daikirai.mixin.LuaEntityAccess;
import xyz.daikirai.module.combat.KillAuraModule;
import xyz.daikirai.util.MoveUtils;
import xyz.daikirai.util.PlayerUtils;

final class LuaGameApi {
   private static final Minecraft MC = Minecraft.func_71410_x();
   private static final LuaValue NIL = LuaValue.NIL;

   private LuaGameApi() {
   }

   static void install(LuaRuntime runtime) {
      runtime.add("client", client());
      runtime.add("player", player(runtime));
      runtime.add("world", world());
      runtime.add("inventory", inventory());
      runtime.add("enums", LuaValueTypes.enums());
      runtime.add("types", LuaValueTypes.types());
   }

   private static LuaTable client() {
      LuaTable client = new LuaTable();
      LuaApi.bind(client, "print", args -> {
         Chat.print(args.arg1().tojstring());
         return NIL;
      });
      LuaApi.bind(client, "message", args -> {
         if (MC.field_71439_g != null) {
            MC.field_71439_g.func_71165_d(args.checkjstring(1));
         }

         return NIL;
      });
      LuaApi.bind(client, "set_timer_speed", args -> {
         double speed = LuaApi.number(args, 1);
         if (!(speed < 0.05) && !(speed > 10.0)) {
            ((IMinecraft)MC).getTimer().field_74278_d = (float)speed;
            return NIL;
         } else {
            throw new LuaError("Timer speed outside supported range");
         }
      });
      LuaApi.bind(client, "force_effects_redraw", args -> {
         Blur.request();
         return NIL;
      });
      LuaApi.bind(client, "is_key_down", args -> {
         int key = args.checkint(1);
         return LuaValueTypes.bool(key >= 0 && key < 256 && Keyboard.isCreated() && Keyboard.isKeyDown(key));
      });
      LuaApi.bind(client, "is_mouse_down", args -> {
         int button = args.checkint(1);
         return LuaValueTypes.bool(Mouse.isCreated() && button >= 0 && button < Mouse.getButtonCount() && Mouse.isButtonDown(button));
      });
      LuaApi.bind(client, "accent_color", args -> LuaValueTypes.num(Theme.accent()));
      LuaApi.bind(client, "theme_color", args -> LuaValueTypes.num(xyz.daikirai.util.Theme.defaultTheme.getRGB(args.optdouble(1, 0.0))));
      LuaApi.bind(client, "fps", args -> LuaValueTypes.num(Minecraft.func_175610_ah()));
      LuaApi.bind(client, "time", args -> LuaValueTypes.num(System.currentTimeMillis()));
      LuaApi.bind(
         client, "current_kill_aura_target", args -> LuaValueTypes.num(KillAuraModule.target == null ? -1.0 : KillAuraModule.target.entity.func_145782_y())
      );
      LuaApi.bind(client, "get_scaled_width", args -> LuaValueTypes.num(new ScaledResolution(MC).func_78326_a()));
      LuaApi.bind(client, "get_scaled_height", args -> LuaValueTypes.num(new ScaledResolution(MC).func_78328_b()));
      LuaApi.bind(client, "get_width", args -> LuaValueTypes.num(MC.field_71443_c));
      LuaApi.bind(client, "get_height", args -> LuaValueTypes.num(MC.field_71440_d));
      return client;
   }

   private static LuaTable player(LuaRuntime runtime) {
      LuaTable player = new LuaTable();
      read(player, "get_input", p -> LuaValueTypes.vec(p.field_70701_bs, p.field_70702_br));
      read(player, "get_yaw", p -> LuaValueTypes.num(p.field_70177_z));
      read(player, "get_pitch", p -> LuaValueTypes.num(p.field_70125_A));
      read(player, "get_prev_yaw", p -> LuaValueTypes.num(p.field_70126_B));
      read(player, "get_prev_pitch", p -> LuaValueTypes.num(p.field_70127_C));
      read(player, "get_motion_x", p -> LuaValueTypes.num(p.field_70159_w));
      read(player, "get_motion_y", p -> LuaValueTypes.num(p.field_70181_x));
      read(player, "get_motion_z", p -> LuaValueTypes.num(p.field_70179_y));
      read(player, "get_motion", p -> LuaValueTypes.vec(p.field_70159_w, p.field_70181_x, p.field_70179_y));
      read(player, "get_position_x", p -> LuaValueTypes.num(p.field_70165_t));
      read(player, "get_position_y", p -> LuaValueTypes.num(p.field_70163_u));
      read(player, "get_position_z", p -> LuaValueTypes.num(p.field_70161_v));
      read(player, "get_position", p -> LuaValueTypes.vec(p.field_70165_t, p.field_70163_u, p.field_70161_v));
      read(player, "get_prev_position_x", p -> LuaValueTypes.num(p.field_70169_q));
      read(player, "get_prev_position_y", p -> LuaValueTypes.num(p.field_70167_r));
      read(player, "get_prev_position_z", p -> LuaValueTypes.num(p.field_70166_s));
      read(player, "get_prev_position", p -> LuaValueTypes.vec(p.field_70169_q, p.field_70167_r, p.field_70166_s));
      read(player, "is_moving", p -> LuaValueTypes.bool(p.field_70701_bs != 0.0F || p.field_70702_br != 0.0F));
      read(player, "is_on_ground", p -> LuaValueTypes.bool(p.field_70122_E));
      read(player, "is_sprinting", p -> LuaValueTypes.bool(p.func_70051_ag()));
      read(player, "is_sneaking", p -> LuaValueTypes.bool(p.func_70093_af()));
      read(player, "is_using_item", p -> LuaValueTypes.bool(p.func_71039_bw()));
      read(player, "is_blocking", p -> LuaValueTypes.bool(p.func_70632_aY()));
      read(player, "is_in_water", p -> LuaValueTypes.bool(p.func_70090_H()));
      read(player, "is_in_lava", p -> LuaValueTypes.bool(p.func_180799_ab()));
      read(player, "is_in_cobweb", p -> LuaValueTypes.bool(((LuaEntityAccess)p).lua$isInWeb()));
      read(player, "is_burning", p -> LuaValueTypes.bool(p.func_70027_ad()));
      read(player, "is_dead", p -> LuaValueTypes.bool(p.field_70128_L || p.func_110143_aJ() <= 0.0F));
      read(player, "is_riding", p -> LuaValueTypes.bool(p.func_70115_ae()));
      read(player, "is_on_ladder", p -> LuaValueTypes.bool(p.func_70617_f_()));
      read(player, "is_on_edge", p -> LuaValueTypes.bool(MC.field_71441_e.func_72945_a(p, p.func_174813_aQ().func_72317_d(0.0, -0.05, 0.0)).isEmpty()));
      read(player, "collided_vertically", p -> LuaValueTypes.bool(p.field_70124_G));
      read(player, "collided_horizontally", p -> LuaValueTypes.bool(p.field_70123_F));
      read(player, "get_ticks_existed", p -> LuaValueTypes.num(p.field_70173_aa));
      read(player, "get_speed", p -> LuaValueTypes.num(Math.hypot(p.field_70159_w, p.field_70179_y)));
      read(player, "get_base_move_speed", p -> LuaValueTypes.num(p.func_70689_ay()));
      read(player, "get_fall_distance", p -> LuaValueTypes.num(p.field_70143_R));
      read(player, "get_health", p -> LuaValueTypes.num(p.func_110143_aJ()));
      read(player, "get_max_health", p -> LuaValueTypes.num(p.func_110138_aP()));
      read(player, "get_absorption", p -> LuaValueTypes.num(p.func_110139_bj()));
      read(player, "get_food_amount", p -> LuaValueTypes.num(p.func_71024_bL().func_75116_a()));
      read(player, "get_hurt_time", p -> LuaValueTypes.num(p.field_70737_aN));
      read(player, "get_held_item_slot", p -> LuaValueTypes.num(p.field_71071_by.field_70461_c));
      read(player, "get_name", p -> LuaValue.valueOf(p.func_70005_c_()));
      read(player, "get_id", p -> LuaValueTypes.num(p.func_145782_y()));
      read(player, "get_facing", p -> LuaValueTypes.num(p.func_174811_aO().func_176745_a()));
      read(player, "get_mouse_over", p -> hit(MC.field_71476_x));
      read(player, "get_active_effects", LuaGameApi::effects);
      action(player, "jump", p -> PlayerUtils.jump());
      action(player, "left_click", p -> ((IMinecraft)MC).invokeClickMouse());
      action(player, "right_click", p -> ((IMinecraft)MC).invokeRightClickMouse());
      action(player, "use_item", p -> MC.field_71442_b.func_78769_a(p, MC.field_71441_e, p.func_70694_bm()));
      action(player, "swing_item", EntityPlayerSP::func_71038_i);
      LuaApi.bind(player, "get_effect", args -> potion(MC.field_71439_g, args.checkint(1)));
      LuaApi.bind(player, "has_effect", args -> LuaValueTypes.bool(!potion(MC.field_71439_g, args.checkint(1)).isnil()));
      LuaApi.bind(player, "set_motion_x", args -> withPlayer(p -> p.field_70159_w = LuaApi.number(args, 1)));
      LuaApi.bind(player, "set_motion_y", args -> withPlayer(p -> p.field_70181_x = LuaApi.number(args, 1)));
      LuaApi.bind(player, "set_motion_z", args -> withPlayer(p -> p.field_70179_y = LuaApi.number(args, 1)));
      LuaApi.bind(player, "set_yaw", args -> withPlayer(p -> p.field_70177_z = (float)LuaApi.number(args, 1)));
      LuaApi.bind(player, "set_pitch", args -> withPlayer(p -> p.field_70125_A = (float)LuaApi.number(args, 1)));
      LuaApi.bind(player, "set_sprinting", args -> withPlayer(p -> p.func_70031_b(args.checkboolean(1))));
      LuaApi.bind(player, "set_sneaking", args -> withPlayer(p -> {
         boolean sneaking = args.checkboolean(1);
         p.field_71158_b.field_78899_d = sneaking;
         p.func_70095_a(sneaking);
      }));
      LuaApi.bind(player, "set_held_item", args -> withPlayer(p -> {
         p.field_71071_by.field_70461_c = hotbarSlot(args, 1);
         if (!runtime.disabling()) {
            PlayerUtils.syncCurrentPlayItem();
         }
      }));
      LuaApi.bind(player, "set_position", args -> withPlayer(p -> {
         Vec3 v = LuaValueTypes.vec(args.arg1());
         p.func_70107_b(v.field_72450_a, v.field_72448_b, v.field_72449_c);
      }));
      LuaApi.bind(player, "set_position_and_update", args -> withPlayer(p -> {
         Vec3 v = LuaValueTypes.vec(args.arg1());
         p.func_70634_a(v.field_72450_a, v.field_72448_b, v.field_72449_c);
      }));
      LuaApi.bind(player, "set_motion", args -> withPlayer(p -> {
         Vec3 v = LuaValueTypes.vec(args.arg1());
         p.field_70159_w = v.field_72450_a;
         p.field_70181_x = v.field_72448_b;
         p.field_70179_y = v.field_72449_c;
      }));
      LuaApi.bind(player, "set_motion_speed", args -> withPlayer(p -> MoveUtils.setSpeed(LuaApi.number(args, 1))));
      LuaApi.bind(player, "set_speed", args -> {
         LuaTable event = args.checktable(1);
         double speed = LuaApi.number(args, 2);
         if (MC.field_71439_g != null) {
            float yaw = MC.field_71439_g.field_70177_z;
            float forward = MC.field_71439_g.field_70701_bs;
            float strafe = MC.field_71439_g.field_70702_br;
            if (forward < 0.0F) {
               yaw += 180.0F;
            }

            if (strafe != 0.0F) {
               yaw -= Math.signum(strafe) * (forward == 0.0F ? 90.0F : Math.signum(forward) * 45.0F);
            }

            event.set("x", (double)(forward == 0.0F && strafe == 0.0F ? 0.0 : -Math.sin(Math.toRadians(yaw)) * speed));
            event.set("z", (double)(forward == 0.0F && strafe == 0.0F ? 0.0 : Math.cos(Math.toRadians(yaw)) * speed));
         }

         return NIL;
      });
      LuaApi.bind(player, "distance_to", args -> distance(new Vec3(LuaApi.number(args, 1), LuaApi.number(args, 2), LuaApi.number(args, 3))));
      LuaApi.bind(player, "distance_to_vec", args -> distance(LuaValueTypes.vec(args.arg1())));
      LuaApi.bind(player, "distance_to_entity", args -> {
         Entity entity = entity(args);
         return entity == null ? NIL : distance(new Vec3(entity.field_70165_t, entity.field_70163_u, entity.field_70161_v));
      });
      LuaApi.bind(
         player,
         "rotations_to",
         args -> {
            if (MC.field_71439_g == null) {
               return NIL;
            }

            Vec3 position = args.arg1().istable()
               ? LuaValueTypes.vec(args.arg1())
               : new Vec3(LuaApi.number(args, 1), LuaApi.number(args, 2), LuaApi.number(args, 3));
            Vec3 eye = MC.field_71439_g.func_174824_e(1.0F);
            double x = position.field_72450_a - eye.field_72450_a;
            double y = position.field_72448_b - eye.field_72448_b;
            double z = position.field_72449_c - eye.field_72449_c;
            return LuaValueTypes.vec(Math.toDegrees(Math.atan2(z, x)) - 90.0, -Math.toDegrees(Math.atan2(y, Math.hypot(x, z))));
         }
      );
      LuaApi.bind(
         player,
         "ray_cast",
         args -> MC.field_71439_g == null
            ? NIL
            : hit(
               PlayerUtils.rayTraceBlocks(Math.max(0.0, Math.min(128.0, LuaApi.number(args, 3))), (float)LuaApi.number(args, 1), (float)LuaApi.number(args, 2))
            )
      );
      LuaApi.bind(
         player,
         "place_block",
         args -> {
            if (MC.field_71439_g != null && MC.field_71441_e != null) {
               ItemStack stack = MC.field_71439_g.field_71071_by.func_70301_a(hotbarSlot(args, 1));
               return stack == null
                  ? LuaValue.FALSE
                  : LuaValueTypes.bool(
                     MC.field_71442_b
                        .func_178890_a(
                           MC.field_71439_g,
                           MC.field_71441_e,
                           stack,
                           LuaValueTypes.pos(args.arg(2)),
                           EnumFacing.func_82600_a(args.checkint(4)),
                           LuaValueTypes.vec(args.arg(3))
                        )
                  );
            } else {
               return LuaValue.FALSE;
            }
         }
      );
      LuaApi.bind(player, "send_packet", args -> LuaPackets.send(args, false));
      LuaApi.bind(player, "send_packet_no_event", args -> LuaPackets.send(args, true));
      return player;
   }

   private static LuaTable world() {
      LuaTable world = new LuaTable();
      LuaApi.bind(world, "get_block_at", args -> block(new BlockPos(LuaApi.number(args, 1), LuaApi.number(args, 2), LuaApi.number(args, 3))));
      LuaApi.bind(world, "get_block_at_vec", args -> block(LuaValueTypes.pos(args.arg1())));
      LuaApi.bind(world, "get_entities", args -> entityIds(MC.field_71441_e == null ? null : MC.field_71441_e.field_72996_f));
      LuaApi.bind(world, "get_players", args -> entityIds(MC.field_71441_e == null ? null : MC.field_71441_e.field_73010_i));
      LuaApi.bind(world, "remove", args -> {
         Entity entity = entity(args);
         if (entity != null && entity != MC.field_71439_g) {
            MC.field_71441_e.func_73028_b(entity.func_145782_y());
         }

         return NIL;
      });
      LuaApi.bind(
         world,
         "get_biome",
         args -> MC.field_71439_g == null ? NIL : LuaValue.valueOf(MC.field_71441_e.func_180494_b(MC.field_71439_g.func_180425_c()).field_76791_y)
      );
      entityRead(world, "get_name", e -> LuaValue.valueOf(e.func_70005_c_()));
      entityRead(world, "get_display_name", e -> LuaValue.valueOf(e.func_145748_c_().func_150254_d()));
      entityRead(world, "get_hurt_time", e -> e instanceof EntityLivingBase ? LuaValueTypes.num(((EntityLivingBase)e).field_70737_aN) : NIL);
      entityRead(world, "get_hurt_resistant_time", e -> LuaValueTypes.num(e.field_70172_ad));
      entityRead(world, "get_health", e -> e instanceof EntityLivingBase ? LuaValueTypes.num(((EntityLivingBase)e).func_110143_aJ()) : NIL);
      entityRead(world, "get_max_health", e -> e instanceof EntityLivingBase ? LuaValueTypes.num(((EntityLivingBase)e).func_110138_aP()) : NIL);
      entityRead(world, "is_sprinting", e -> LuaValueTypes.bool(e.func_70051_ag()));
      entityRead(world, "is_sneaking", e -> LuaValueTypes.bool(e.func_70093_af()));
      entityRead(world, "is_invisible", e -> LuaValueTypes.bool(e.func_82150_aj()));
      entityRead(world, "is_burning", e -> LuaValueTypes.bool(e.func_70027_ad()));
      entityRead(world, "is_riding", e -> LuaValueTypes.bool(e.func_70115_ae()));
      entityRead(world, "get_facing", e -> LuaValueTypes.num(e.func_174811_aO().func_176745_a()));
      entityRead(world, "get_yaw", e -> LuaValueTypes.num(e.field_70177_z));
      entityRead(world, "get_pitch", e -> LuaValueTypes.num(e.field_70125_A));
      entityRead(world, "get_ticks_existed", e -> LuaValueTypes.num(e.field_70173_aa));
      entityRead(world, "is_player", e -> LuaValueTypes.bool(e instanceof EntityPlayer));
      entityRead(world, "is_bot", e -> LuaValueTypes.bool(BotCheck.isBot(e)));
      entityRead(world, "is_target", e -> LuaValueTypes.bool(KillAuraModule.target != null && KillAuraModule.target.entity == e));
      entityRead(world, "is_friend", e -> LuaValueTypes.bool(Friends.isFriend(e.func_70005_c_())));
      entityRead(world, "held_item", e -> {
         ItemStack stack = e instanceof EntityLivingBase ? ((EntityLivingBase)e).func_70694_bm() : null;
         return stack == null ? NIL : LuaValue.valueOf(stack.func_77977_a());
      });
      entityRead(world, "get_width", e -> LuaValueTypes.num(e.field_70130_N));
      entityRead(world, "get_height", e -> LuaValueTypes.num(e.field_70131_O));
      entityRead(world, "get_position_x", e -> LuaValueTypes.num(e.field_70165_t));
      entityRead(world, "get_position_y", e -> LuaValueTypes.num(e.field_70163_u));
      entityRead(world, "get_position_z", e -> LuaValueTypes.num(e.field_70161_v));
      entityRead(world, "get_position", e -> LuaValueTypes.vec(e.field_70165_t, e.field_70163_u, e.field_70161_v));
      entityRead(world, "get_prev_position_x", e -> LuaValueTypes.num(e.field_70169_q));
      entityRead(world, "get_prev_position_y", e -> LuaValueTypes.num(e.field_70167_r));
      entityRead(world, "get_prev_position_z", e -> LuaValueTypes.num(e.field_70166_s));
      entityRead(world, "get_prev_position", e -> LuaValueTypes.vec(e.field_70169_q, e.field_70167_r, e.field_70166_s));
      entityRead(world, "get_active_effects", e -> e instanceof EntityLivingBase ? effects((EntityLivingBase)e) : new LuaTable());
      LuaApi.bind(world, "get_effect", args -> {
         Entity entity = entity(args);
         return entity instanceof EntityLivingBase ? potion((EntityLivingBase)entity, args.checkint(2)) : NIL;
      });
      LuaApi.bind(world, "has_effect", args -> {
         Entity entity = entity(args);
         return LuaValueTypes.bool(entity instanceof EntityLivingBase && !potion((EntityLivingBase)entity, args.checkint(2)).isnil());
      });
      return world;
   }

   private static LuaTable inventory() {
      LuaTable inventory = new LuaTable();
      LuaApi.bind(inventory, "get_item", args -> item(stack(args.checkint(1))));
      LuaApi.bind(inventory, "get_item_in_window", args -> {
         Container container = window(args.checkint(1));
         int slot = args.checkint(2);
         return container != null && slot >= 0 && slot < container.field_75151_b.size() ? item(container.func_75139_a(slot).func_75211_c()) : NIL;
      });
      LuaApi.bind(
         inventory,
         "current_inventory",
         args -> MC.field_71462_r instanceof GuiContainer ? LuaValue.valueOf(PlayerUtils.screenName(MC.field_71462_r).toLowerCase(Locale.ROOT)) : NIL
      );
      LuaApi.bind(inventory, "player_inventory_id", args -> LuaValueTypes.num(MC.field_71439_g == null ? -1.0 : MC.field_71439_g.field_71069_bz.field_75152_c));
      LuaApi.bind(inventory, "lower_container_id", args -> LuaValueTypes.num(MC.field_71439_g == null ? -1.0 : MC.field_71439_g.field_71069_bz.field_75152_c));
      LuaApi.bind(inventory, "upper_container_id", args -> LuaValueTypes.num(MC.field_71439_g == null ? -1.0 : MC.field_71439_g.field_71070_bA.field_75152_c));
      LuaApi.bind(inventory, "window_click", args -> click(args.checkint(1), args.checkint(2), args.checkint(3), args.checkint(4)));
      LuaApi.bind(inventory, "drop", args -> click(playerWindow(), inventorySlot(args.checkint(1)), args.checkboolean(2) ? 1 : 0, 4));
      LuaApi.bind(inventory, "shift", args -> click(playerWindow(), inventorySlot(args.checkint(1)), 0, 1));
      LuaApi.bind(inventory, "swap", args -> click(playerWindow(), inventorySlot(args.checkint(1)), hotbarSlot(args, 2), 2));
      LuaApi.bind(inventory, "get_damage_reduction", args -> {
         ItemStack stack = stack(args.checkint(1));
         return LuaValueTypes.num(stack != null && stack.func_77973_b() instanceof ItemArmor ? ((ItemArmor)stack.func_77973_b()).field_77879_b : 0.0);
      });
      LuaApi.bind(inventory, "get_damage_amount", args -> {
         ItemStack stack = stack(args.checkint(1));
         return LuaValueTypes.num(stack != null && stack.func_77973_b() instanceof ItemSword ? ((ItemSword)stack.func_77973_b()).func_150931_i() : 0.0);
      });
      LuaApi.bind(inventory, "get_harvest_level", args -> {
         ItemStack stack = stack(args.checkint(1));
         return LuaValueTypes.num(stack == null ? 0.0 : stack.func_150997_a(Blocks.field_150348_b));
      });
      return inventory;
   }

   private static int inventorySlot(int slot) {
      if (slot >= 0 && slot < 9) {
         return slot + 36;
      } else {
         return slot < 36 ? slot : 44 - slot;
      }
   }

   private static int playerWindow() {
      return MC.field_71439_g == null ? -1 : MC.field_71439_g.field_71069_bz.field_75152_c;
   }

   private static LuaValue click(int window, int slot, int button, int mode) {
      Container container = window(window);
      return container != null && slot >= -999 && slot < container.field_75151_b.size() && mode >= 0 && mode <= 6
         ? item(MC.field_71442_b.func_78753_a(window, slot, button, mode, MC.field_71439_g))
         : NIL;
   }

   private static Container window(int id) {
      if (MC.field_71439_g == null) {
         return null;
      } else if (MC.field_71439_g.field_71070_bA.field_75152_c == id) {
         return MC.field_71439_g.field_71070_bA;
      } else {
         return MC.field_71439_g.field_71069_bz.field_75152_c == id ? MC.field_71439_g.field_71069_bz : null;
      }
   }

   private static ItemStack stack(int slot) {
      return MC.field_71439_g != null && slot >= 0 && slot < MC.field_71439_g.field_71071_by.func_70302_i_()
         ? MC.field_71439_g.field_71071_by.func_70301_a(slot)
         : null;
   }

   private static LuaValue item(ItemStack stack) {
      if (stack == null) {
         return NIL;
      }

      LuaTable item = new LuaTable();
      item.set("name", stack.func_77973_b().func_77658_a());
      item.set("display_name", stack.func_82833_r());
      item.set("max_stack_size", stack.func_77976_d());
      item.set("stack_size", stack.field_77994_a);
      item.set("max_damage", stack.func_77958_k());
      item.set("damage", stack.func_77952_i());
      item.set("solid", LuaValueTypes.bool(stack.func_77973_b() instanceof ItemBlock && ((ItemBlock)stack.func_77973_b()).func_179223_d().func_149686_d()));
      LuaTable enchantments = new LuaTable();
      NBTTagList tags = stack.func_77986_q();
      if (tags != null) {
         for (int index = 0; index < tags.func_74745_c(); index++) {
            NBTTagCompound tag = tags.func_150305_b(index);
            LuaTable entry = new LuaTable();
            entry.set("id", tag.func_74765_d("id"));
            entry.set("level", tag.func_74765_d("lvl"));
            enchantments.set(index + 1, entry);
         }
      }

      item.set("enchantments", enchantments);
      LuaTable potions = new LuaTable();
      if (stack.func_77973_b() == Items.field_151068_bn) {
         List<PotionEffect> list = Items.field_151068_bn.func_77832_l(stack);
         if (list != null) {
            for (PotionEffect potion : list) {
               potions.set(potions.length() + 1, potion(potion));
            }
         }
      }

      item.set("potions", potions);
      return item;
   }

   private static LuaValue block(BlockPos pos) {
      if (MC.field_71441_e != null && MC.field_71439_g != null && MC.field_71441_e.func_175667_e(pos)) {
         Block block = MC.field_71441_e.func_180495_p(pos).func_177230_c();
         LuaTable value = new LuaTable();
         value.set("name", block.func_149739_a());
         value.set("display_name", block.func_149732_F());
         value.set("full_block", LuaValueTypes.bool(block.func_149688_o().func_76230_c() && block.func_149686_d()));
         value.set("translucent", LuaValueTypes.bool(!block.func_149662_c()));
         value.set("block_hardness", block.func_176195_g(MC.field_71441_e, pos));
         value.set("relative_hardness", block.func_180647_a(MC.field_71439_g, MC.field_71441_e, pos));
         value.set("slipperiness", block.field_149765_K);
         return value;
      } else {
         return NIL;
      }
   }

   private static LuaValue distance(Vec3 point) {
      return MC.field_71439_g == null ? NIL : LuaValueTypes.num(MC.field_71439_g.func_70011_f(point.field_72450_a, point.field_72448_b, point.field_72449_c));
   }

   private static LuaValue hit(MovingObjectPosition hit) {
      if (hit == null) {
         return NIL;
      }

      LuaTable result = new LuaTable();
      result.set("hit_type", hit.field_72313_a.ordinal());
      result.set("side_hit", hit.field_178784_b != null ? hit.field_178784_b.func_176745_a() : 0);
      result.set("pos", hit.func_178782_a() == null ? NIL : LuaValueTypes.pos(hit.func_178782_a()));
      result.set(
         "hit_vec",
         hit.field_72307_f == null ? NIL : LuaValueTypes.vec(hit.field_72307_f.field_72450_a, hit.field_72307_f.field_72448_b, hit.field_72307_f.field_72449_c)
      );
      result.set("hit_entity_id", hit.field_72308_g == null ? 0 : hit.field_72308_g.func_145782_y());
      return result;
   }

   private static LuaValue effects(EntityLivingBase entity) {
      LuaTable effects = new LuaTable();

      for (PotionEffect effect : entity.func_70651_bq()) {
         effects.set(effects.length() + 1, potion(effect));
      }

      return effects;
   }

   private static LuaValue potion(EntityLivingBase entity, int id) {
      return entity != null && id >= 0 && id < Potion.field_76425_a.length && Potion.field_76425_a[id] != null
         ? potion(entity.func_70660_b(Potion.field_76425_a[id]))
         : NIL;
   }

   private static LuaValue potion(PotionEffect effect) {
      if (effect == null) {
         return NIL;
      }

      Potion potion = Potion.field_76425_a[effect.func_76456_a()];
      LuaTable value = new LuaTable();
      value.set("id", effect.func_76456_a());
      value.set("amplifier", effect.func_76458_c());
      value.set("duration", effect.func_76459_b());
      if (potion != null) {
         value.set("color", potion.func_76401_j());
         value.set("name", potion.func_76393_a());
         value.set("bad_effect", LuaValueTypes.bool(potion.func_76398_f()));
      }

      return value;
   }

   private static Entity entity(Varargs args) {
      return MC.field_71441_e == null ? null : MC.field_71441_e.func_73045_a(args.checkint(1));
   }

   private static LuaValue entityIds(List<? extends Entity> entities) {
      LuaTable result = new LuaTable();
      if (entities != null) {
         for (Entity entity : entities) {
            result.set(result.length() + 1, LuaValueTypes.num(entity.func_145782_y()));
         }
      }

      return result;
   }

   private static void entityRead(LuaTable table, String name, Function<Entity, LuaValue> reader) {
      LuaApi.bind(table, name, args -> {
         Entity entity = entity(args);
         return entity == null ? NIL : reader.apply(entity);
      });
   }

   private static void read(LuaTable table, String name, Function<EntityPlayerSP, LuaValue> reader) {
      LuaApi.bind(table, name, args -> MC.field_71439_g == null ? NIL : reader.apply(MC.field_71439_g));
   }

   private static void action(LuaTable table, String name, Consumer<EntityPlayerSP> action) {
      LuaApi.bind(table, name, args -> withPlayer(action));
   }

   private static LuaValue withPlayer(Consumer<EntityPlayerSP> action) {
      if (MC.field_71439_g != null) {
         action.accept(MC.field_71439_g);
      }

      return NIL;
   }

   private static int hotbarSlot(Varargs args, int index) {
      int slot = args.checkint(index);
      if (slot >= 0 && slot <= 8) {
         return slot;
      } else {
         throw new LuaError("Hotbar slot must be between 0 and 8");
      }
   }
}
