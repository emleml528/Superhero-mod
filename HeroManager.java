package de.superhero;

import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.AbstractFireBlock;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LightningEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerAbilities;
import net.minecraft.entity.projectile.FireballEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.packet.s2c.play.EntityVelocityUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.SubtitleS2CPacket;
import net.minecraft.network.packet.s2c.play.TitleFadeS2CPacket;
import net.minecraft.network.packet.s2c.play.TitleS2CPacket;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameRules;
import net.minecraft.world.RaycastContext;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Serverseitige Logik aller Heldenkräfte. */
public final class HeroManager {
    public static final float MAX_ENERGY = 100f;
    /** Spieler, die gerade durch Blöcke phasen (wird auch vom Client-Teil gepflegt). */
    public static final Set<UUID> PHASING = ConcurrentHashMap.newKeySet();

    private static final Map<UUID, Rt> RT = new HashMap<>();
    private static final UUID HP_ID = UUID.fromString("5c0b2e0e-6a53-4f2a-9a7b-1d5f6a8c9e01");

    /** Laufzeitdaten pro Spieler. */
    public static final class Rt {
        public Hero hero;
        public float energy = MAX_ENERGY;
        public final int[] cd = new int[2];
        public final int[] cdMax = new int[2];
        public final boolean[] active = new boolean[2];
        public final boolean[] held = new boolean[2];
        int tick;
        boolean slamming;
        double slamY;
        int slamTimeout;
        int safeFall;
        int msgCd;
    }

    private HeroManager() {}

    public static Rt rt(ServerPlayerEntity p) {
        return RT.computeIfAbsent(p.getUuid(), u -> new Rt());
    }

    // ------------------------------------------------------------------ Lebenszyklus

    public static void onJoin(ServerPlayerEntity p) {
        Rt r = rt(p);
        Integer idx = HeroState.get(p.server).heroes.get(p.getUuid());
        r.hero = idx == null ? null : Hero.byIndex(idx);
        fullReset(p, r);
        if (r.hero != null) {
            p.sendMessage(Text.literal("Willkommen zurück, " + r.hero.title + "! Drücke H für deine Kräfte.")
                .styled(s -> s.withColor(r.hero.color)));
        }
    }

    public static void onLeave(ServerPlayerEntity p) {
        Rt r = RT.get(p.getUuid());
        if (r != null) hardStop(p, r);
        PHASING.remove(p.getUuid());
        RT.remove(p.getUuid());
    }

    public static void onRespawn(ServerPlayerEntity p) {
        Rt r = rt(p);
        fullReset(p, r);
    }

    private static void fullReset(ServerPlayerEntity p, Rt r) {
        PHASING.remove(p.getUuid());
        r.energy = MAX_ENERGY;
        for (int i = 0; i < 2; i++) {
            r.cd[i] = 0;
            r.cdMax[i] = 0;
            r.active[i] = false;
            r.held[i] = false;
        }
        r.slamming = false;
        r.safeFall = 0;
        restoreAbilities(p);
        sync(p, r);
    }

    /** Beendet alle laufenden Kräfte sauber (z. B. beim Heldenwechsel). */
    private static void hardStop(ServerPlayerEntity p, Rt r) {
        if (PHASING.contains(p.getUuid())) exitPhase(p, r);
        p.removeStatusEffect(StatusEffects.INVISIBILITY);
        applyHealthBonus(p, 0);
        restoreAbilities(p);
    }

    public static void setHero(ServerPlayerEntity p, Hero hero, boolean announce) {
        HeroState st = HeroState.get(p.server);
        if (hero == null) st.heroes.remove(p.getUuid());
        else st.heroes.put(p.getUuid(), hero.ordinal());
        st.markDirty();
        Rt r = rt(p);
        hardStop(p, r);
        r.hero = hero;
        fullReset(p, r);
        if (announce && hero != null) announce(p, hero);
    }

    /** Wird vom Superserum aufgerufen: zufälliger (neuer) Held. */
    public static void rollHero(ServerPlayerEntity p) {
        Rt r = rt(p);
        List<Hero> pool = new ArrayList<>(List.of(Hero.values()));
        if (r.hero != null && pool.size() > 1) pool.remove(r.hero);
        Hero h = pool.get(p.getRandom().nextInt(pool.size()));
        setHero(p, h, true);
    }

    private static void announce(ServerPlayerEntity p, Hero h) {
        p.networkHandler.sendPacket(new TitleFadeS2CPacket(10, 70, 25));
        p.networkHandler.sendPacket(new SubtitleS2CPacket(Text.literal(h.tagline).formatted(Formatting.GRAY)));
        p.networkHandler.sendPacket(new TitleS2CPacket(
            Text.literal(h.title.toUpperCase()).styled(s -> s.withColor(h.color).withBold(true))));
        p.sendMessage(Text.literal("Du bist jetzt ").formatted(Formatting.GRAY)
            .append(Text.literal(h.title).styled(s -> s.withColor(h.color).withBold(true)))
            .append(Text.literal("! Taste R / G = Kräfte, H = Heldenmenü.").formatted(Formatting.GRAY)));
        ServerWorld w = p.getServerWorld();
        w.spawnParticles(ParticleTypes.TOTEM_OF_UNDYING, p.getX(), p.getY() + 1, p.getZ(), 80, 0.5, 0.9, 0.5, 0.4);
        w.spawnParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 1, p.getZ(), 40, 0.4, 0.9, 0.4, 0.15);
        sound(w, p, SoundEvents.ITEM_TOTEM_USE, 1f, 1f);
        sound(w, p, SoundEvents.BLOCK_BEACON_ACTIVATE, 1f, 1.4f);
    }

    // ------------------------------------------------------------------ Eingabe

    public static void press(ServerPlayerEntity p, int slot, boolean down) {
        Rt r = RT.get(p.getUuid());
        if (r == null || r.hero == null || slot < 0 || slot > 1) return;
        if (!p.isAlive() || p.isSpectator()) return;
        Hero.Power pw = r.hero.powers[slot];
        switch (pw.type()) {
            case HOLD -> {
                r.held[slot] = down;
                if (down && r.energy < 8f) msg(p, r, "Zu wenig Energie!");
            }
            case TOGGLE -> {
                if (!down) return;
                if (r.active[slot]) {
                    stopPower(p, r, slot);
                } else if (r.cd[slot] > 0) {
                    // noch kurz gesperrt
                } else if (r.energy < 10f) {
                    msg(p, r, "Zu wenig Energie!");
                } else {
                    startPower(p, r, slot);
                }
            }
            case INSTANT -> {
                if (!down) return;
                if (r.cd[slot] > 0) return;
                if (r.energy < pw.cost()) {
                    msg(p, r, "Zu wenig Energie!");
                    return;
                }
                if (fire(p, r, slot)) {
                    r.energy -= pw.cost();
                    r.cd[slot] = pw.cooldown();
                    r.cdMax[slot] = pw.cooldown();
                }
            }
        }
    }

    private static void startPower(ServerPlayerEntity p, Rt r, int slot) {
        ServerWorld w = p.getServerWorld();
        Hero h = r.hero;
        if (h == Hero.SOLARIS && slot == 0) {
            PlayerAbilities a = p.getAbilities();
            a.allowFlying = true;
            a.flying = true;
            a.setFlySpeed(0.06f);
            p.sendAbilitiesUpdate();
            p.setVelocity(p.getVelocity().add(0, 0.4, 0));
            p.velocityModified = true;
            w.spawnParticles(ParticleTypes.CLOUD, p.getX(), p.getY(), p.getZ(), 20, 0.4, 0.1, 0.4, 0.05);
            sound(w, p, SoundEvents.ENTITY_ENDER_DRAGON_FLAP, 0.8f, 1.4f);
        } else if (h == Hero.PHANTOM && slot == 0) {
            PHASING.add(p.getUuid());
            PlayerAbilities a = p.getAbilities();
            a.allowFlying = true;
            a.flying = true;
            a.setFlySpeed(0.06f);
            p.sendAbilitiesUpdate();
            w.spawnParticles(ParticleTypes.PORTAL, p.getX(), p.getY() + 1, p.getZ(), 40, 0.4, 0.8, 0.4, 0.3);
            sound(w, p, SoundEvents.ENTITY_ENDERMAN_TELEPORT, 0.7f, 0.6f);
        } else if (h == Hero.PHANTOM && slot == 1) {
            w.spawnParticles(ParticleTypes.SMOKE, p.getX(), p.getY() + 1, p.getZ(), 30, 0.4, 0.8, 0.4, 0.05);
            sound(w, p, SoundEvents.ENTITY_ILLUSIONER_MIRROR_MOVE, 1f, 1f);
        } else if (h == Hero.INFERNO && slot == 1) {
            sound(w, p, SoundEvents.ITEM_FIRECHARGE_USE, 1f, 0.7f);
        }
        r.active[slot] = true;
    }

    private static void stopPower(ServerPlayerEntity p, Rt r, int slot) {
        Hero h = r.hero;
        ServerWorld w = p.getServerWorld();
        if (h == Hero.PHANTOM && slot == 0) {
            if (!exitPhase(p, r)) return; // steckt noch in Blöcken -> bleibt aktiv
            sound(w, p, SoundEvents.ENTITY_ENDERMAN_TELEPORT, 0.7f, 1.2f);
        } else if (h == Hero.SOLARIS && slot == 0) {
            restoreAbilities(p);
            if (!p.isOnGround() && !p.isCreative()) {
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOW_FALLING, 200, 0, false, false, true));
            }
        } else if (h == Hero.PHANTOM && slot == 1) {
            p.removeStatusEffect(StatusEffects.INVISIBILITY);
            w.spawnParticles(ParticleTypes.SMOKE, p.getX(), p.getY() + 1, p.getZ(), 20, 0.4, 0.8, 0.4, 0.05);
        }
        r.active[slot] = false;
        if (h.powers[slot].type() == Hero.Type.TOGGLE) {
            r.cd[slot] = Math.max(r.cd[slot], 10);
            r.cdMax[slot] = Math.max(r.cdMax[slot], 10);
        }
    }

    // ------------------------------------------------------------------ Tick

    public static void tick(ServerPlayerEntity p) {
        Rt r = RT.get(p.getUuid());
        if (r == null || r.hero == null) return;
        r.tick++;
        if (!p.isAlive()) return;
        ServerWorld w = p.getServerWorld();
        Hero h = r.hero;

        for (int i = 0; i < 2; i++) if (r.cd[i] > 0) r.cd[i]--;
        if (r.msgCd > 0) r.msgCd--;

        boolean using = false;
        for (int slot = 0; slot < 2; slot++) {
            Hero.Power pw = h.powers[slot];
            if (pw.type() == Hero.Type.HOLD) {
                boolean on = r.active[slot];
                r.active[slot] = r.held[slot] && (on ? r.energy > 0 : r.energy > 8f);
            }
            if (r.active[slot]) using |= tickPower(p, r, w, slot);
        }

        passives(p, r, w, h);

        if (r.safeFall > 0) {
            r.safeFall--;
            p.fallDistance = 0;
        }
        if (r.slamming) {
            p.fallDistance = 0;
            r.slamTimeout--;
            boolean landed = p.isOnGround() && r.slamTimeout < 96;
            if (landed) shockwave(p, w, (float) MathHelper.clamp((r.slamY - p.getY()) / 5.0, 1.0, 3.0));
            if (landed || p.isTouchingWater() || r.slamTimeout <= 0) r.slamming = false;
        }

        if (!using && r.energy < MAX_ENERGY) {
            r.energy = Math.min(MAX_ENERGY, r.energy + 0.3f);
        }

        if (r.tick % 2 == 0) sync(p, r);
    }

    /** @return true, wenn die Kraft Energie "benutzt" (Regeneration pausiert). */
    private static boolean tickPower(ServerPlayerEntity p, Rt r, ServerWorld w, int slot) {
        Hero h = r.hero;
        float drain = h.powers[slot].cost();
        boolean phase = false;

        switch (h) {
            case SOLARIS -> {
                if (slot == 0) {
                    PlayerAbilities a = p.getAbilities();
                    float target = p.isSprinting() ? 0.09f : 0.06f;
                    if (!a.allowFlying || a.getFlySpeed() != target) {
                        a.allowFlying = true;
                        a.setFlySpeed(target);
                        p.sendAbilitiesUpdate();
                    }
                    p.fallDistance = 0;
                    if (!a.flying) drain = 0;
                    else if (p.isSprinting()) drain *= 1.8f;
                    if (a.flying && r.tick % 3 == 0) {
                        w.spawnParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 0.2, p.getZ(), 1, 0.15, 0.05, 0.15, 0.0);
                    }
                } else {
                    laser(p, r, w);
                }
            }
            case PHANTOM -> {
                if (slot == 0) {
                    phase = true;
                    PlayerAbilities a = p.getAbilities();
                    if (!a.allowFlying || !a.flying || a.getFlySpeed() != 0.06f) {
                        a.allowFlying = true;
                        a.flying = true;
                        a.setFlySpeed(0.06f);
                        p.sendAbilitiesUpdate();
                    }
                    PHASING.add(p.getUuid());
                    p.fallDistance = 0;
                    if (r.tick % 4 == 0) {
                        w.spawnParticles(ParticleTypes.PORTAL, p.getX(), p.getY() + 1, p.getZ(), 3, 0.3, 0.6, 0.3, 0.2);
                    }
                    if (r.energy <= 0) drain = 0;
                } else if (r.tick % 10 == 0) {
                    p.addStatusEffect(new StatusEffectInstance(StatusEffects.INVISIBILITY, 40, 0, true, false, false));
                }
            }
            case INFERNO -> {
                if (slot == 1) aura(p, r, w);
            }
            default -> { }
        }

        if (drain > 0) r.energy = Math.max(0, r.energy - drain);
        if (r.energy <= 0 && r.active[slot] && h.powers[slot].type() != Hero.Type.HOLD) {
            stopPower(p, r, slot);
        } else if (r.energy <= 0) {
            r.active[slot] = false;
        }
        return drain > 0 || phase;
    }

    private static void passives(ServerPlayerEntity p, Rt r, ServerWorld w, Hero h) {
        if (r.tick % 20 != 0) return;
        switch (h) {
            case SOLARIS -> {
                eff(p, StatusEffects.STRENGTH, 0, 60);
                if (r.tick % 40 == 0 && w.isDay() && w.isSkyVisible(p.getBlockPos())) {
                    eff(p, StatusEffects.REGENERATION, 0, 60);
                }
            }
            case PHANTOM -> {
                eff(p, StatusEffects.NIGHT_VISION, 0, 320);
                eff(p, StatusEffects.SPEED, 0, 60);
            }
            case TITAN -> eff(p, StatusEffects.RESISTANCE, 0, 60);
            case BLITZ -> {
                eff(p, StatusEffects.SPEED, 1, 60);
                eff(p, StatusEffects.HASTE, 1, 60);
            }
            case INFERNO -> eff(p, StatusEffects.FIRE_RESISTANCE, 0, 60);
        }
        applyHealthBonus(p, h == Hero.TITAN ? 12.0 : h == Hero.INFERNO ? 4.0 : 0.0);
    }

    private static void eff(ServerPlayerEntity p, StatusEffect e, int amp, int dur) {
        p.addStatusEffect(new StatusEffectInstance(e, dur, amp, true, false, false));
    }

    private static void applyHealthBonus(ServerPlayerEntity p, double amount) {
        EntityAttributeInstance ai = p.getAttributeInstance(EntityAttributes.GENERIC_MAX_HEALTH);
        if (ai == null) return;
        EntityAttributeModifier m = ai.getModifier(HP_ID);
        if (amount <= 0) {
            if (m != null) ai.removeModifier(HP_ID);
        } else if (m == null || m.getValue() != amount) {
            if (m != null) ai.removeModifier(HP_ID);
            ai.addTemporaryModifier(new EntityAttributeModifier(HP_ID, "Superhero health", amount,
                EntityAttributeModifier.Operation.ADDITION));
        }
    }

    // ------------------------------------------------------------------ Fähigkeiten (instant)

    private static boolean fire(ServerPlayerEntity p, Rt r, int slot) {
        ServerWorld w = p.getServerWorld();
        Hero h = r.hero;
        if (h == Hero.TITAN) return slot == 0 ? slam(p, r, w) : titanJump(p, r, w);
        if (h == Hero.BLITZ) return slot == 0 ? dash(p, r, w) : thunder(p, r, w);
        if (h == Hero.INFERNO && slot == 0) return fireball(p, w);
        return false;
    }

    private static boolean slam(ServerPlayerEntity p, Rt r, ServerWorld w) {
        if (p.isOnGround()) {
            shockwave(p, w, 1.0f);
            return true;
        }
        r.slamming = true;
        r.slamY = p.getY();
        r.slamTimeout = 100;
        p.setVelocity(0, -2.8, 0);
        p.velocityModified = true;
        p.networkHandler.sendPacket(new EntityVelocityUpdateS2CPacket(p));
        sound(w, p, SoundEvents.ENTITY_PLAYER_ATTACK_KNOCKBACK, 1f, 0.5f);
        return true;
    }

    private static void shockwave(ServerPlayerEntity p, ServerWorld w, float scale) {
        double radius = 4.0 + 1.5 * scale;
        float dmg = 5f * scale;
        Box box = p.getBoundingBox().expand(radius, 2.5, radius);
        for (Entity e : w.getOtherEntities(p, box, en -> en instanceof LivingEntity && en.isAlive())) {
            double dx = e.getX() - p.getX();
            double dz = e.getZ() - p.getZ();
            double d = Math.sqrt(dx * dx + dz * dz);
            if (d > radius) continue;
            double f = 1.0 - d / radius;
            Vec3d dir = d < 0.01 ? new Vec3d(0, 0, 0) : new Vec3d(dx / d, 0, dz / d);
            e.damage(w.getDamageSources().playerAttack(p), (float) (dmg * (0.4 + 0.6 * f)));
            e.addVelocity(dir.x * 1.2 * (0.5 + f), 0.55 + 0.45 * f, dir.z * 1.2 * (0.5 + f));
            e.velocityModified = true;
        }
        BlockState below = w.getBlockState(p.getBlockPos().down());
        if (below.isAir()) below = Blocks.DIRT.getDefaultState();
        BlockStateParticleEffect dust = new BlockStateParticleEffect(ParticleTypes.BLOCK, below);
        for (double rad = 1.0; rad <= radius; rad += 1.3) {
            int n = (int) (rad * 7);
            for (int i = 0; i < n; i++) {
                double ang = (Math.PI * 2 * i) / n;
                w.spawnParticles(dust, p.getX() + Math.cos(ang) * rad, p.getY() + 0.15, p.getZ() + Math.sin(ang) * rad,
                    2, 0.1, 0.1, 0.1, 0.25);
            }
        }
        w.spawnParticles(ParticleTypes.EXPLOSION, p.getX(), p.getY() + 0.3, p.getZ(), 3, 0.5, 0.1, 0.5, 0.0);
        sound(w, p, SoundEvents.ENTITY_GENERIC_EXPLODE, 1.2f, 0.6f);
        sound(w, p, SoundEvents.BLOCK_ANVIL_LAND, 1.0f, 0.5f);
    }

    private static boolean titanJump(ServerPlayerEntity p, Rt r, ServerWorld w) {
        Vec3d look = p.getRotationVec(1f);
        double hx = look.x, hz = look.z;
        double hl = Math.sqrt(hx * hx + hz * hz);
        if (hl > 0.001) {
            hx /= hl;
            hz /= hl;
        }
        p.setVelocity(hx * 1.4, 1.15 + Math.max(0, look.y) * 0.5, hz * 1.4);
        p.velocityModified = true;
        p.networkHandler.sendPacket(new EntityVelocityUpdateS2CPacket(p));
        r.safeFall = 140;
        w.spawnParticles(ParticleTypes.CLOUD, p.getX(), p.getY() + 0.1, p.getZ(), 30, 0.5, 0.1, 0.5, 0.1);
        sound(w, p, SoundEvents.ENTITY_IRON_GOLEM_ATTACK, 1f, 0.6f);
        return true;
    }

    private static boolean dash(ServerPlayerEntity p, Rt r, ServerWorld w) {
        Vec3d eye = p.getEyePos();
        Vec3d dir = p.getRotationVec(1f);
        double max = 14;
        BlockHitResult hit = w.raycast(new RaycastContext(eye, eye.add(dir.multiply(max)),
            RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, p));
        double dist = hit.getType() == HitResult.Type.MISS ? max : Math.max(0, eye.distanceTo(hit.getPos()) - 0.6);
        Box bb = p.getBoundingBox();
        Vec3d delta = null;
        for (double d = dist; d > 0.5; d -= 0.5) {
            Vec3d dl = dir.multiply(d);
            if (isFree(w, p, bb.offset(dl))) {
                delta = dl;
                break;
            }
        }
        if (delta == null) {
            msg(p, r, "Kein Platz für den Blitzschritt!");
            return false;
        }
        Vec3d start = p.getPos().add(0, 1, 0);
        Vec3d end = start.add(delta);
        double len = delta.length();
        for (double d = 0; d < len; d += 0.5) {
            Vec3d q = start.add(delta.multiply(d / len));
            w.spawnParticles(ParticleTypes.ELECTRIC_SPARK, q.x, q.y, q.z, 3, 0.25, 0.4, 0.25, 0.05);
        }
        Box path = bb.stretch(delta).expand(1.0);
        for (Entity e : w.getOtherEntities(p, path, en -> en instanceof LivingEntity && en.isAlive())) {
            if (e.getBoundingBox().expand(0.8).raycast(start, end).isPresent()) {
                e.damage(w.getDamageSources().playerAttack(p), 6f);
                w.spawnParticles(ParticleTypes.ELECTRIC_SPARK, e.getX(), e.getBodyY(0.5), e.getZ(), 20, 0.3, 0.5, 0.3, 0.3);
            }
        }
        sound(w, p, SoundEvents.ENTITY_LIGHTNING_BOLT_IMPACT, 0.5f, 2.0f);
        p.requestTeleport(p.getX() + delta.x, p.getY() + delta.y, p.getZ() + delta.z);
        p.fallDistance = 0;
        sound(w, p, SoundEvents.ENTITY_LIGHTNING_BOLT_IMPACT, 0.5f, 2.0f);
        return true;
    }

    private static boolean thunder(ServerPlayerEntity p, Rt r, ServerWorld w) {
        Trace t = trace(p, 60);
        if (!t.hit()) {
            msg(p, r, "Kein Ziel im Blick!");
            return false;
        }
        LightningEntity bolt = EntityType.LIGHTNING_BOLT.create(w);
        if (bolt == null) return false;
        bolt.refreshPositionAfterTeleport(t.pos().x, t.pos().y, t.pos().z);
        bolt.setChanneler(p);
        w.spawnEntity(bolt);
        w.spawnParticles(ParticleTypes.ELECTRIC_SPARK, t.pos().x, t.pos().y + 0.5, t.pos().z, 60, 1.2, 0.8, 1.2, 0.4);
        return true;
    }

    private static boolean fireball(ServerPlayerEntity p, ServerWorld w) {
        Vec3d look = p.getRotationVec(1f);
        FireballEntity fb = new FireballEntity(w, p, look.x, look.y, look.z, 2);
        fb.setPosition(p.getX() + look.x * 1.2, p.getEyeY() + look.y * 1.2 - 0.2, p.getZ() + look.z * 1.2);
        fb.setVelocity(look.multiply(1.6));
        w.spawnEntity(fb);
        sound(w, p, SoundEvents.ENTITY_BLAZE_SHOOT, 1f, 0.8f);
        return true;
    }

    // ------------------------------------------------------------------ Fähigkeiten (dauerhaft)

    private static void laser(ServerPlayerEntity p, Rt r, ServerWorld w) {
        Trace t = trace(p, 48);
        Vec3d start = t.eye().add(0, -0.12, 0).add(t.dir().multiply(0.6));
        Vec3d end = t.pos();
        double len = start.distanceTo(end);
        DustParticleEffect dust = new DustParticleEffect(new Vector3f(1.0f, 0.12f, 0.08f), 1.1f);
        for (double d = 0; d < len; d += 0.6) {
            Vec3d q = start.add(t.dir().multiply(d));
            w.spawnParticles(dust, q.x, q.y, q.z, 1, 0.02, 0.02, 0.02, 0.0);
        }
        w.spawnParticles(ParticleTypes.FLAME, end.x, end.y, end.z, 3, 0.1, 0.1, 0.1, 0.02);
        if (r.tick % 5 == 0 && t.entity() instanceof LivingEntity le) {
            le.damage(w.getDamageSources().playerAttack(p), 3f);
            le.setOnFireFor(4);
        }
        if (r.tick % 8 == 0 && t.block() != null && p.getRandom().nextFloat() < 0.5f
            && w.getGameRules().getBoolean(GameRules.DO_MOB_GRIEFING)) {
            BlockPos fp = t.block().getBlockPos().offset(t.block().getSide());
            if (w.getBlockState(fp).isAir()) {
                BlockState fire = AbstractFireBlock.getState(w, fp);
                if (fire.canPlaceAt(w, fp)) w.setBlockState(fp, fire);
            }
        }
        if (r.tick % 10 == 0) sound(w, p, SoundEvents.BLOCK_FIRE_AMBIENT, 1.0f, 1.8f);
    }

    private static void aura(ServerPlayerEntity p, Rt r, ServerWorld w) {
        for (int i = 0; i < 3; i++) {
            double ang = r.tick * 0.35 + i * 2.1;
            double rad = 1.5 + p.getRandom().nextDouble() * 2.5;
            w.spawnParticles(ParticleTypes.FLAME, p.getX() + Math.cos(ang) * rad, p.getY() + 0.2 + p.getRandom().nextDouble() * 1.6,
                p.getZ() + Math.sin(ang) * rad, 1, 0.05, 0.1, 0.05, 0.01);
        }
        if (r.tick % 6 == 0) {
            w.spawnParticles(ParticleTypes.LAVA, p.getX(), p.getY() + 1, p.getZ(), 1, 1.5, 0.6, 1.5, 0.0);
        }
        if (r.tick % 10 == 0) {
            for (Entity e : w.getOtherEntities(p, p.getBoundingBox().expand(4.5),
                en -> en instanceof LivingEntity && en.isAlive() && en.squaredDistanceTo(p) < 20.25)) {
                e.damage(w.getDamageSources().playerAttack(p), 2f);
                e.setOnFireFor(5);
            }
        }
        if (r.tick % 20 == 0) sound(w, p, SoundEvents.BLOCK_FIRE_AMBIENT, 1.0f, 0.8f);
    }

    // ------------------------------------------------------------------ Hilfsfunktionen

    private record Trace(Vec3d pos, Entity entity, BlockHitResult block, Vec3d eye, Vec3d dir, boolean hit) {}

    private static Trace trace(ServerPlayerEntity p, double range) {
        ServerWorld w = p.getServerWorld();
        Vec3d eye = p.getEyePos();
        Vec3d dir = p.getRotationVec(1f);
        Vec3d end = eye.add(dir.multiply(range));
        BlockHitResult bh = w.raycast(new RaycastContext(eye, end,
            RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, p));
        boolean blockHit = bh.getType() != HitResult.Type.MISS;
        Vec3d stop = blockHit ? bh.getPos() : end;
        EntityHitResult eh = ProjectileUtil.raycast(p, eye, stop, new Box(eye, stop).expand(1.0),
            e -> !e.isSpectator() && e.canHit() && e.isAlive(), eye.squaredDistanceTo(stop));
        if (eh != null) return new Trace(eh.getPos(), eh.getEntity(), null, eye, dir, true);
        return new Trace(stop, null, blockHit ? bh : null, eye, dir, blockHit);
    }

    private static boolean isFree(ServerWorld w, ServerPlayerEntity p, Box box) {
        return !w.getBlockCollisions(p, box).iterator().hasNext();
    }

    /** Beendet das Phasen. Gibt false zurück, wenn kein freier Platz in der Nähe gefunden wurde. */
    private static boolean exitPhase(ServerPlayerEntity p, Rt r) {
        ServerWorld w = p.getServerWorld();
        Box bb = p.getBoundingBox();
        boolean ok = isFree(w, p, bb);
        if (!ok) {
            for (int dy = 1; dy <= 48; dy++) {
                if (isFree(w, p, bb.offset(0, dy, 0))) {
                    p.requestTeleport(p.getX(), p.getY() + dy, p.getZ());
                    ok = true;
                    break;
                }
            }
        }
        if (!ok) {
            msg(p, r, "Du steckst in Blöcken - suche freien Raum!");
            return false;
        }
        PHASING.remove(p.getUuid());
        restoreAbilities(p);
        return true;
    }

    private static void restoreAbilities(ServerPlayerEntity p) {
        PlayerAbilities a = p.getAbilities();
        boolean allow = p.isCreative() || p.isSpectator();
        a.allowFlying = allow;
        if (!allow) a.flying = false;
        a.setFlySpeed(0.05f);
        p.sendAbilitiesUpdate();
    }

    private static void msg(ServerPlayerEntity p, Rt r, String text) {
        if (r.msgCd > 0) return;
        r.msgCd = 20;
        p.sendMessage(Text.literal(text).formatted(Formatting.RED), true);
    }

    private static void sound(ServerWorld w, ServerPlayerEntity p, SoundEvent s, float vol, float pitch) {
        w.playSound(null, p.getX(), p.getY(), p.getZ(), s, SoundCategory.PLAYERS, vol, pitch);
    }

    public static void sync(ServerPlayerEntity p, Rt r) {
        if (p.networkHandler == null) return;
        PacketByteBuf b = PacketByteBufs.create();
        b.writeInt(r.hero == null ? -1 : r.hero.ordinal());
        b.writeFloat(r.energy);
        for (int i = 0; i < 2; i++) {
            b.writeShort(r.cd[i]);
            b.writeShort(r.cdMax[i]);
            b.writeBoolean(r.active[i]);
        }
        b.writeBoolean(PHASING.contains(p.getUuid()));
        ServerPlayNetworking.send(p, Net.SYNC, b);
    }
}
