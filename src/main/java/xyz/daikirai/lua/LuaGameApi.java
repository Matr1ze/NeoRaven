package xyz.daikirai.lua;

import java.util.List;
import java.util.function.Function;
import java.util.function.Consumer;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.inventory.Container;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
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
import xyz.daikirai.mixin.IMinecraft;
import xyz.daikirai.module.combat.KillAuraModule;
import xyz.daikirai.util.MoveUtils;
import xyz.daikirai.util.PlayerUtils;
import xyz.daikirai.util.Theme;

import static xyz.daikirai.lua.LuaApi.bind;
import static xyz.daikirai.lua.LuaApi.number;
import static xyz.daikirai.lua.LuaValueTypes.*;

final class LuaGameApi {
    private static final Minecraft MC = Minecraft.getMinecraft();
    private static final LuaValue NIL = LuaValue.NIL;

    private LuaGameApi() {}

    static void install(LuaRuntime runtime) {
        runtime.add("client", client());
        runtime.add("player", player(runtime));
        runtime.add("world", world());
        runtime.add("inventory", inventory());
        runtime.add("enums", enums());
        runtime.add("types", types());
    }

    private static LuaTable client() {
        LuaTable client = new LuaTable();
        bind(client, "print", args -> {
            Chat.print(args.arg1().tojstring());
            return NIL;
        });
        bind(client, "message", args -> {
            if (MC.thePlayer != null) MC.thePlayer.sendChatMessage(args.checkjstring(1));
            return NIL;
        });
        bind(client, "set_timer_speed", args -> {
            double speed = number(args, 1);
            if (speed < 0.05 || speed > 10) throw new LuaError("Timer speed outside supported range");
            ((IMinecraft) MC).getTimer().timerSpeed = (float) speed;
            return NIL;
        });
        bind(client, "force_effects_redraw", args -> {
            xyz.daikirai.gui.onyx.render.Blur.request();
            return NIL;
        });
        bind(client, "is_key_down", args -> {
            int key = args.checkint(1);
            return bool(key >= 0 && key < Keyboard.KEYBOARD_SIZE && Keyboard.isCreated() && Keyboard.isKeyDown(key));
        });
        bind(client, "is_mouse_down", args -> {
            int button = args.checkint(1);
            return bool(Mouse.isCreated() && button >= 0 && button < Mouse.getButtonCount() && Mouse.isButtonDown(button));
        });
        bind(client, "accent_color", args -> num(xyz.daikirai.gui.onyx.material.Theme.accent()));
        bind(client, "theme_color", args -> num(Theme.defaultTheme.getRGB(args.optdouble(1, 0))));
        bind(client, "fps", args -> num(Minecraft.getDebugFPS()));
        bind(client, "time", args -> num(System.currentTimeMillis()));
        bind(client, "current_kill_aura_target", args -> num(KillAuraModule.target == null ? -1 : KillAuraModule.target.entity.getEntityId()));
        bind(client, "get_scaled_width", args -> num(new ScaledResolution(MC).getScaledWidth()));
        bind(client, "get_scaled_height", args -> num(new ScaledResolution(MC).getScaledHeight()));
        bind(client, "get_width", args -> num(MC.displayWidth));
        bind(client, "get_height", args -> num(MC.displayHeight));
        return client;
    }

    private static LuaTable player(LuaRuntime runtime) {
        LuaTable player = new LuaTable();
        read(player, "get_input", p -> vec(p.moveForward, p.moveStrafing));
        read(player, "get_yaw", p -> num(p.rotationYaw));
        read(player, "get_pitch", p -> num(p.rotationPitch));
        read(player, "get_prev_yaw", p -> num(p.prevRotationYaw));
        read(player, "get_prev_pitch", p -> num(p.prevRotationPitch));
        read(player, "get_motion_x", p -> num(p.motionX));
        read(player, "get_motion_y", p -> num(p.motionY));
        read(player, "get_motion_z", p -> num(p.motionZ));
        read(player, "get_motion", p -> vec(p.motionX, p.motionY, p.motionZ));
        read(player, "get_position_x", p -> num(p.posX));
        read(player, "get_position_y", p -> num(p.posY));
        read(player, "get_position_z", p -> num(p.posZ));
        read(player, "get_position", p -> vec(p.posX, p.posY, p.posZ));
        read(player, "get_prev_position_x", p -> num(p.prevPosX));
        read(player, "get_prev_position_y", p -> num(p.prevPosY));
        read(player, "get_prev_position_z", p -> num(p.prevPosZ));
        read(player, "get_prev_position", p -> vec(p.prevPosX, p.prevPosY, p.prevPosZ));
        read(player, "is_moving", p -> bool(p.moveForward != 0 || p.moveStrafing != 0));
        read(player, "is_on_ground", p -> bool(p.onGround));
        read(player, "is_sprinting", p -> bool(p.isSprinting()));
        read(player, "is_sneaking", p -> bool(p.isSneaking()));
        read(player, "is_using_item", p -> bool(p.isUsingItem()));
        read(player, "is_blocking", p -> bool(p.isBlocking()));
        read(player, "is_in_water", p -> bool(p.isInWater()));
        read(player, "is_in_lava", p -> bool(p.isInLava()));
        read(player, "is_in_cobweb", p -> bool(((xyz.daikirai.mixin.LuaEntityAccess) p).lua$isInWeb()));
        read(player, "is_burning", p -> bool(p.isBurning()));
        read(player, "is_dead", p -> bool(p.isDead || p.getHealth() <= 0));
        read(player, "is_riding", p -> bool(p.isRiding()));
        read(player, "is_on_ladder", p -> bool(p.isOnLadder()));
        read(player, "is_on_edge", p -> bool(MC.theWorld.getCollidingBoundingBoxes(p, p.getEntityBoundingBox().offset(0, -0.05, 0)).isEmpty()));
        read(player, "collided_vertically", p -> bool(p.isCollidedVertically));
        read(player, "collided_horizontally", p -> bool(p.isCollidedHorizontally));
        read(player, "get_ticks_existed", p -> num(p.ticksExisted));
        read(player, "get_speed", p -> num(Math.hypot(p.motionX, p.motionZ)));
        read(player, "get_base_move_speed", p -> num(p.getAIMoveSpeed()));
        read(player, "get_fall_distance", p -> num(p.fallDistance));
        read(player, "get_health", p -> num(p.getHealth()));
        read(player, "get_max_health", p -> num(p.getMaxHealth()));
        read(player, "get_absorption", p -> num(p.getAbsorptionAmount()));
        read(player, "get_food_amount", p -> num(p.getFoodStats().getFoodLevel()));
        read(player, "get_hurt_time", p -> num(p.hurtTime));
        read(player, "get_held_item_slot", p -> num(p.inventory.currentItem));
        read(player, "get_name", p -> LuaValue.valueOf(p.getName()));
        read(player, "get_id", p -> num(p.getEntityId()));
        read(player, "get_facing", p -> num(p.getHorizontalFacing().getIndex()));
        read(player, "get_mouse_over", p -> hit(MC.objectMouseOver));
        read(player, "get_active_effects", LuaGameApi::effects);
        action(player, "jump", p -> PlayerUtils.jump());
        action(player, "left_click", p -> ((IMinecraft) MC).invokeClickMouse());
        action(player, "right_click", p -> ((IMinecraft) MC).invokeRightClickMouse());
        action(player, "use_item", p -> MC.playerController.sendUseItem(p, MC.theWorld, p.getHeldItem()));
        action(player, "swing_item", EntityPlayerSP::swingItem);
        bind(player, "get_effect", args -> potion(MC.thePlayer, args.checkint(1)));
        bind(player, "has_effect", args -> bool(!potion(MC.thePlayer, args.checkint(1)).isnil()));
        bind(player, "set_motion_x", args -> withPlayer(p -> p.motionX = number(args, 1)));
        bind(player, "set_motion_y", args -> withPlayer(p -> p.motionY = number(args, 1)));
        bind(player, "set_motion_z", args -> withPlayer(p -> p.motionZ = number(args, 1)));
        bind(player, "set_yaw", args -> withPlayer(p -> p.rotationYaw = (float) number(args, 1)));
        bind(player, "set_pitch", args -> withPlayer(p -> p.rotationPitch = (float) number(args, 1)));
        bind(player, "set_sprinting", args -> withPlayer(p -> p.setSprinting(args.checkboolean(1))));
        bind(player, "set_sneaking", args -> withPlayer(p -> {
            boolean sneaking = args.checkboolean(1);
            p.movementInput.sneak = sneaking;
            p.setSneaking(sneaking);
        }));
        bind(player, "set_held_item", args -> withPlayer(p -> {
            p.inventory.currentItem = hotbarSlot(args, 1);
            // Disable callbacks restore local state. Let the normal controller update send
            // the selection once, unless an actual click needs to synchronize it sooner.
            if (!runtime.disabling()) PlayerUtils.syncCurrentPlayItem();
        }));
        bind(player, "set_position", args -> withPlayer(p -> {
            Vec3 v = vec(args.arg1());
            p.setPosition(v.xCoord, v.yCoord, v.zCoord);
        }));
        bind(player, "set_position_and_update", args -> withPlayer(p -> {
            Vec3 v = vec(args.arg1());
            p.setPositionAndUpdate(v.xCoord, v.yCoord, v.zCoord);
        }));
        bind(player, "set_motion", args -> withPlayer(p -> {
            Vec3 v = vec(args.arg1());
            p.motionX = v.xCoord;
            p.motionY = v.yCoord;
            p.motionZ = v.zCoord;
        }));
        bind(player, "set_motion_speed", args -> withPlayer(p -> MoveUtils.setSpeed(number(args, 1))));
        bind(player, "set_speed", args -> {
            LuaTable event = args.checktable(1);
            double speed = number(args, 2);
            if (MC.thePlayer != null) {
                float yaw = MC.thePlayer.rotationYaw;
                float forward = MC.thePlayer.moveForward;
                float strafe = MC.thePlayer.moveStrafing;
                if (forward < 0) yaw += 180;
                if (strafe != 0) yaw -= Math.signum(strafe) * (forward == 0 ? 90 : Math.signum(forward) * 45);
                event.set("x", forward == 0 && strafe == 0 ? 0 : -Math.sin(Math.toRadians(yaw)) * speed);
                event.set("z", forward == 0 && strafe == 0 ? 0 : Math.cos(Math.toRadians(yaw)) * speed);
            }
            return NIL;
        });
        bind(player, "distance_to", args -> distance(new Vec3(number(args, 1), number(args, 2), number(args, 3))));
        bind(player, "distance_to_vec", args -> distance(vec(args.arg1())));
        bind(player, "distance_to_entity", args -> {
            Entity entity = entity(args);
            return entity == null ? NIL : distance(new Vec3(entity.posX, entity.posY, entity.posZ));
        });
        bind(player, "rotations_to", args -> {
            if (MC.thePlayer == null) return NIL;
            Vec3 position = args.arg1().istable() ? vec(args.arg1())
                    : new Vec3(number(args, 1), number(args, 2), number(args, 3));
            Vec3 eye = MC.thePlayer.getPositionEyes(1);
            double x = position.xCoord - eye.xCoord;
            double y = position.yCoord - eye.yCoord;
            double z = position.zCoord - eye.zCoord;
            return vec(Math.toDegrees(Math.atan2(z, x)) - 90, -Math.toDegrees(Math.atan2(y, Math.hypot(x, z))));
        });
        bind(player, "ray_cast", args -> MC.thePlayer == null ? NIL : hit(PlayerUtils.rayTraceBlocks(
                Math.max(0, Math.min(128, number(args, 3))), (float) number(args, 1), (float) number(args, 2))));
        bind(player, "place_block", args -> {
            if (MC.thePlayer == null || MC.theWorld == null) return LuaValue.FALSE;
            ItemStack stack = MC.thePlayer.inventory.getStackInSlot(hotbarSlot(args, 1));
            if (stack == null) return LuaValue.FALSE;
            return bool(MC.playerController.onPlayerRightClick(MC.thePlayer, MC.theWorld, stack,
                    pos(args.arg(2)), EnumFacing.getFront(args.checkint(4)), vec(args.arg(3))));
        });
        bind(player, "send_packet", args -> LuaPackets.send(args, false));
        bind(player, "send_packet_no_event", args -> LuaPackets.send(args, true));
        return player;
    }

    private static LuaTable world() {
        LuaTable world = new LuaTable();
        bind(world, "get_block_at", args -> block(new BlockPos(number(args, 1), number(args, 2), number(args, 3))));
        bind(world, "get_block_at_vec", args -> block(pos(args.arg1())));
        bind(world, "get_entities", args -> entityIds(MC.theWorld == null ? null : MC.theWorld.loadedEntityList));
        bind(world, "get_players", args -> entityIds(MC.theWorld == null ? null : MC.theWorld.playerEntities));
        bind(world, "remove", args -> {
            Entity entity = entity(args);
            if (entity != null && entity != MC.thePlayer) MC.theWorld.removeEntityFromWorld(entity.getEntityId());
            return NIL;
        });
        bind(world, "get_biome", args -> MC.thePlayer == null ? NIL :
                LuaValue.valueOf(MC.theWorld.getBiomeGenForCoords(MC.thePlayer.getPosition()).biomeName));
        entityRead(world, "get_name", e -> LuaValue.valueOf(e.getName()));
        entityRead(world, "get_display_name", e -> LuaValue.valueOf(e.getDisplayName().getFormattedText()));
        entityRead(world, "get_hurt_time", e -> e instanceof EntityLivingBase ? num(((EntityLivingBase) e).hurtTime) : NIL);
        entityRead(world, "get_hurt_resistant_time", e -> num(e.hurtResistantTime));
        entityRead(world, "get_health", e -> e instanceof EntityLivingBase ? num(((EntityLivingBase) e).getHealth()) : NIL);
        entityRead(world, "get_max_health", e -> e instanceof EntityLivingBase ? num(((EntityLivingBase) e).getMaxHealth()) : NIL);
        entityRead(world, "is_sprinting", e -> bool(e.isSprinting()));
        entityRead(world, "is_sneaking", e -> bool(e.isSneaking()));
        entityRead(world, "is_invisible", e -> bool(e.isInvisible()));
        entityRead(world, "is_burning", e -> bool(e.isBurning()));
        entityRead(world, "is_riding", e -> bool(e.isRiding()));
        entityRead(world, "get_facing", e -> num(e.getHorizontalFacing().getIndex()));
        entityRead(world, "get_yaw", e -> num(e.rotationYaw));
        entityRead(world, "get_pitch", e -> num(e.rotationPitch));
        entityRead(world, "get_ticks_existed", e -> num(e.ticksExisted));
        entityRead(world, "is_player", e -> bool(e instanceof EntityPlayer));
        entityRead(world, "is_bot", e -> bool(BotCheck.isBot(e)));
        entityRead(world, "is_target", e -> bool(KillAuraModule.target != null && KillAuraModule.target.entity == e));
        entityRead(world, "is_friend", e -> bool(Friends.isFriend(e.getName())));
        entityRead(world, "held_item", e -> {
            ItemStack stack = e instanceof EntityLivingBase ? ((EntityLivingBase) e).getHeldItem() : null;
            return stack == null ? NIL : LuaValue.valueOf(stack.getUnlocalizedName());
        });
        entityRead(world, "get_width", e -> num(e.width));
        entityRead(world, "get_height", e -> num(e.height));
        entityRead(world, "get_position_x", e -> num(e.posX));
        entityRead(world, "get_position_y", e -> num(e.posY));
        entityRead(world, "get_position_z", e -> num(e.posZ));
        entityRead(world, "get_position", e -> vec(e.posX, e.posY, e.posZ));
        entityRead(world, "get_prev_position_x", e -> num(e.prevPosX));
        entityRead(world, "get_prev_position_y", e -> num(e.prevPosY));
        entityRead(world, "get_prev_position_z", e -> num(e.prevPosZ));
        entityRead(world, "get_prev_position", e -> vec(e.prevPosX, e.prevPosY, e.prevPosZ));
        entityRead(world, "get_active_effects", e -> e instanceof EntityLivingBase ? effects((EntityLivingBase) e) : new LuaTable());
        bind(world, "get_effect", args -> {
            Entity entity = entity(args);
            return entity instanceof EntityLivingBase ? potion((EntityLivingBase) entity, args.checkint(2)) : NIL;
        });
        bind(world, "has_effect", args -> {
            Entity entity = entity(args);
            return bool(entity instanceof EntityLivingBase && !potion((EntityLivingBase) entity, args.checkint(2)).isnil());
        });
        return world;
    }

    private static LuaTable inventory() {
        LuaTable inventory = new LuaTable();
        bind(inventory, "get_item", args -> item(stack(args.checkint(1))));
        bind(inventory, "get_item_in_window", args -> {
            Container container = window(args.checkint(1));
            int slot = args.checkint(2);
            return container == null || slot < 0 || slot >= container.inventorySlots.size()
                    ? NIL : item(container.getSlot(slot).getStack());
        });
        bind(inventory, "current_inventory", args -> MC.currentScreen instanceof GuiContainer
                ? LuaValue.valueOf(PlayerUtils.screenName(MC.currentScreen).toLowerCase(java.util.Locale.ROOT)) : NIL);
        bind(inventory, "player_inventory_id", args -> num(MC.thePlayer == null ? -1 : MC.thePlayer.inventoryContainer.windowId));
        bind(inventory, "lower_container_id", args -> num(MC.thePlayer == null ? -1 : MC.thePlayer.inventoryContainer.windowId));
        bind(inventory, "upper_container_id", args -> num(MC.thePlayer == null ? -1 : MC.thePlayer.openContainer.windowId));
        bind(inventory, "window_click", args -> click(args.checkint(1), args.checkint(2), args.checkint(3), args.checkint(4)));
        bind(inventory, "drop", args -> click(playerWindow(), inventorySlot(args.checkint(1)), args.checkboolean(2) ? 1 : 0, 4));
        bind(inventory, "shift", args -> click(playerWindow(), inventorySlot(args.checkint(1)), 0, 1));
        bind(inventory, "swap", args -> click(playerWindow(), inventorySlot(args.checkint(1)), hotbarSlot(args, 2), 2));
        bind(inventory, "get_damage_reduction", args -> {
            ItemStack stack = stack(args.checkint(1));
            return num(stack != null && stack.getItem() instanceof net.minecraft.item.ItemArmor
                    ? ((net.minecraft.item.ItemArmor) stack.getItem()).damageReduceAmount : 0);
        });
        bind(inventory, "get_damage_amount", args -> {
            ItemStack stack = stack(args.checkint(1));
            return num(stack != null && stack.getItem() instanceof net.minecraft.item.ItemSword
                    ? ((net.minecraft.item.ItemSword) stack.getItem()).getDamageVsEntity() : 0);
        });
        bind(inventory, "get_harvest_level", args -> {
            ItemStack stack = stack(args.checkint(1));
            return num(stack == null ? 0 : stack.getStrVsBlock(net.minecraft.init.Blocks.stone));
        });
        return inventory;
    }

    private static int inventorySlot(int slot) {
        if (slot >= 0 && slot < 9) return slot + 36;
        if (slot < 36) return slot;
        return 44 - slot;
    }

    private static int playerWindow() {
        return MC.thePlayer == null ? -1 : MC.thePlayer.inventoryContainer.windowId;
    }

    private static LuaValue click(int window, int slot, int button, int mode) {
        Container container = window(window);
        if (container == null || slot < -999 || slot >= container.inventorySlots.size() || mode < 0 || mode > 6) return NIL;
        return item(MC.playerController.windowClick(window, slot, button, mode, MC.thePlayer));
    }

    private static Container window(int id) {
        if (MC.thePlayer == null) return null;
        if (MC.thePlayer.openContainer.windowId == id) return MC.thePlayer.openContainer;
        if (MC.thePlayer.inventoryContainer.windowId == id) return MC.thePlayer.inventoryContainer;
        return null;
    }

    private static ItemStack stack(int slot) {
        return MC.thePlayer != null && slot >= 0 && slot < MC.thePlayer.inventory.getSizeInventory()
                ? MC.thePlayer.inventory.getStackInSlot(slot) : null;
    }

    private static LuaValue item(ItemStack stack) {
        if (stack == null) return NIL;
        LuaTable item = new LuaTable();
        item.set("name", stack.getItem().getUnlocalizedName());
        item.set("display_name", stack.getDisplayName());
        item.set("max_stack_size", stack.getMaxStackSize());
        item.set("stack_size", stack.stackSize);
        item.set("max_damage", stack.getMaxDamage());
        item.set("damage", stack.getItemDamage());
        item.set("solid", bool(stack.getItem() instanceof ItemBlock && ((ItemBlock) stack.getItem()).getBlock().isFullCube()));
        LuaTable enchantments = new LuaTable();
        net.minecraft.nbt.NBTTagList tags = stack.getEnchantmentTagList();
        if (tags != null) {
            for (int index = 0; index < tags.tagCount(); index++) {
                net.minecraft.nbt.NBTTagCompound tag = tags.getCompoundTagAt(index);
                LuaTable entry = new LuaTable();
                entry.set("id", tag.getShort("id"));
                entry.set("level", tag.getShort("lvl"));
                enchantments.set(index + 1, entry);
            }
        }
        item.set("enchantments", enchantments);
        LuaTable potions = new LuaTable();
        if (stack.getItem() == Items.potionitem) {
            List<PotionEffect> list = Items.potionitem.getEffects(stack);
            if (list != null) {
                for (PotionEffect potion : list) potions.set(potions.length() + 1, potion(potion));
            }
        }
        item.set("potions", potions);
        return item;
    }

    private static LuaValue block(BlockPos pos) {
        if (MC.theWorld == null || MC.thePlayer == null || !MC.theWorld.isBlockLoaded(pos)) return NIL;
        Block block = MC.theWorld.getBlockState(pos).getBlock();
        LuaTable value = new LuaTable();
        value.set("name", block.getUnlocalizedName());
        value.set("display_name", block.getLocalizedName());
        // Air inherits Block.isFullCube() in vanilla 1.8.9, despite having no collision shape.
        value.set("full_block", bool(block.getMaterial().blocksMovement() && block.isFullCube()));
        value.set("translucent", bool(!block.isOpaqueCube()));
        value.set("block_hardness", block.getBlockHardness(MC.theWorld, pos));
        value.set("relative_hardness", block.getPlayerRelativeBlockHardness(MC.thePlayer, MC.theWorld, pos));
        value.set("slipperiness", block.slipperiness);
        return value;
    }

    private static LuaValue distance(Vec3 point) {
        return MC.thePlayer == null ? NIL : num(MC.thePlayer.getDistance(point.xCoord, point.yCoord, point.zCoord));
    }

    private static LuaValue hit(MovingObjectPosition hit) {
        if (hit == null) return NIL;
        LuaTable result = new LuaTable();
        result.set("hit_type", hit.typeOfHit.ordinal());
        result.set("side_hit", hit.sideHit != null ? hit.sideHit.getIndex() : 0);
        result.set("pos", hit.getBlockPos() == null ? NIL : pos(hit.getBlockPos()));
        result.set("hit_vec", hit.hitVec == null ? NIL : vec(hit.hitVec.xCoord, hit.hitVec.yCoord, hit.hitVec.zCoord));
        result.set("hit_entity_id", hit.entityHit == null ? 0 : hit.entityHit.getEntityId());
        return result;
    }

    private static LuaValue effects(EntityLivingBase entity) {
        LuaTable effects = new LuaTable();
        for (PotionEffect effect : entity.getActivePotionEffects()) effects.set(effects.length() + 1, potion(effect));
        return effects;
    }

    private static LuaValue potion(EntityLivingBase entity, int id) {
        if (entity == null || id < 0 || id >= Potion.potionTypes.length || Potion.potionTypes[id] == null) return NIL;
        return potion(entity.getActivePotionEffect(Potion.potionTypes[id]));
    }

    private static LuaValue potion(PotionEffect effect) {
        if (effect == null) return NIL;
        Potion potion = Potion.potionTypes[effect.getPotionID()];
        LuaTable value = new LuaTable();
        value.set("id", effect.getPotionID());
        value.set("amplifier", effect.getAmplifier());
        value.set("duration", effect.getDuration());
        if (potion != null) {
            value.set("color", potion.getLiquidColor());
            value.set("name", potion.getName());
            value.set("bad_effect", bool(potion.isBadEffect()));
        }
        return value;
    }

    private static Entity entity(Varargs args) {
        return MC.theWorld == null ? null : MC.theWorld.getEntityByID(args.checkint(1));
    }

    private static LuaValue entityIds(List<? extends Entity> entities) {
        LuaTable result = new LuaTable();
        if (entities != null) {
            for (Entity entity : entities) result.set(result.length() + 1, num(entity.getEntityId()));
        }
        return result;
    }

    private static void entityRead(LuaTable table, String name, Function<Entity, LuaValue> reader) {
        bind(table, name, args -> {
            Entity entity = entity(args);
            return entity == null ? NIL : reader.apply(entity);
        });
    }

    private static void read(LuaTable table, String name, Function<EntityPlayerSP, LuaValue> reader) {
        bind(table, name, args -> MC.thePlayer == null ? NIL : reader.apply(MC.thePlayer));
    }

    private static void action(LuaTable table, String name, Consumer<EntityPlayerSP> action) {
        bind(table, name, args -> withPlayer(action));
    }

    private static LuaValue withPlayer(Consumer<EntityPlayerSP> action) {
        if (MC.thePlayer != null) action.accept(MC.thePlayer);
        return NIL;
    }

    private static int hotbarSlot(Varargs args, int index) {
        int slot = args.checkint(index);
        if (slot < 0 || slot > 8) throw new LuaError("Hotbar slot must be between 0 and 8");
        return slot;
    }
}
