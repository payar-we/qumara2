package com.qumara.mod.client;

import com.qumara.mod.entity.QumaraEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.Vec3;

/** Cinematica de aparicion: una camara falsa gira alrededor del boss. */
public class Cinematic {
    private static QumaraEntity boss;
    private static ArmorStand camera;
    private static int lastSeen = -1;

    public static void tick(Minecraft mc) {
        if (mc.level == null || mc.player == null) {
            boss = null;
            camera = null;
            return;
        }
        if (mc.isPaused()) return;
        if (boss == null) {
            for (Entity e : mc.level.entitiesForRendering()) {
                if (e instanceof QumaraEntity q && q.getId() != lastSeen && q.isAlive()
                        && q.state() == QumaraEntity.INTRO && q.stateTicks < 40 && q.distanceTo(mc.player) < 40) {
                    boss = q;
                    lastSeen = q.getId();
                    camera = new ArmorStand(mc.level, q.getX(), q.getY(), q.getZ());
                    move(true);
                    mc.setCameraEntity(camera);
                    break;
                }
            }
            return;
        }
        boolean finished = boss.isRemoved() || boss.state() != QumaraEntity.INTRO
                || !mc.player.isAlive() || mc.options.keyJump.isDown();
        if (finished) {
            mc.setCameraEntity(mc.player);
            boss = null;
            camera = null;
            return;
        }
        move(false);
    }

    private static void move(boolean first) {
        float p = Mth.clamp(boss.stateTicks / (float) QumaraEntity.INTRO_TICKS, 0f, 1f);
        float front = (boss.getYRot() + 90f) * Mth.DEG_TO_RAD;
        float angle = front + Mth.sin(p * Mth.PI * 1.5f) * 1.4f;
        float radius = Mth.lerp(p, 15f, 9f);
        double height = Mth.lerp(p, 2.0f, 6.0f);
        Vec3 look = boss.position().add(0, 3.5, 0);
        Vec3 eye = boss.position().add(Mth.cos(angle) * radius, height, Mth.sin(angle) * radius);
        // Si hay una pared en medio, acerca la camara
        var hit = boss.level().clip(new net.minecraft.world.level.ClipContext(look, eye,
                net.minecraft.world.level.ClipContext.Block.VISUAL,
                net.minecraft.world.level.ClipContext.Fluid.NONE, boss));
        eye = look.add(hit.getLocation().subtract(look).scale(0.9));
        Vec3 d = look.subtract(eye);
        float yaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90f;
        float pitch = (float) -(Mth.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * Mth.RAD_TO_DEG);
        double y = eye.y - camera.getEyeHeight();

        float oldYaw = first ? yaw : camera.getYRot();
        camera.xo = first ? eye.x : camera.getX();
        camera.yo = first ? y : camera.getY();
        camera.zo = first ? eye.z : camera.getZ();
        camera.xOld = camera.xo;
        camera.yOld = camera.yo;
        camera.zOld = camera.zo;
        camera.xRotO = first ? pitch : camera.getXRot();
        yaw = oldYaw + Mth.wrapDegrees(yaw - oldYaw);
        camera.yRotO = oldYaw;
        camera.yHeadRotO = oldYaw;
        camera.setPos(eye.x, y, eye.z);
        camera.setYRot(yaw);
        camera.setXRot(pitch);
        camera.yHeadRot = yaw;
    }

    public static void overlay(GuiGraphics gui) {
        if (boss == null) return;
        Minecraft mc = Minecraft.getInstance();
        int w = gui.guiWidth();
        int h = gui.guiHeight();
        int bar = h / 8;
        gui.fill(0, 0, w, bar, 0xFF000000);
        gui.fill(0, h - bar, w, h, 0xFF000000);
        gui.drawCenteredString(mc.font, Component.translatable("qumara.saltar"), w / 2, h - bar / 2 - 4, 0x999999);
        if (boss.stateTicks > 180) {
            gui.pose().pushPose();
            gui.pose().translate(w / 2f, h - bar - 40f, 0);
            gui.pose().scale(3f, 3f, 1f);
            gui.drawCenteredString(mc.font, "QUMARA", 0, 0, 0xC77DFF);
            gui.pose().popPose();
        }
    }
}
