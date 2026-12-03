package dev.unlimitedvoid.entity;

import dev.unlimitedvoid.*;
import dev.unlimitedvoid.server.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.EnumSet;

public final class SukunaCombatGoal extends Goal {
    private static final double MELEE_RANGE_SQ = NpcMeleeRules.REACH * NpcMeleeRules.REACH;
    private static final int SLASH_INTERVAL = 22;
    private static final int INFINITY_PROBE_INTERVAL = 44;
    private final JujutsuNpc npc;
    private LivingEntity target;
    private long ready, rareAt, nextFootwork, nextCounter, nextEscapeStep, reengageUntil;
    private long nextSlashAt, nextProbeAt;
    private boolean escapingPurple;
    private int scan;

    public SukunaCombatGoal(JujutsuNpc npc) {
        this.npc = npc;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    private LivingEntity find() {
        // Keep watching the cast that drove us outside ordinary acquisition range.
        if ((escapingPurple || npc.level().getGameTime() < reengageUntil) && target instanceof JujutsuNpc gojo
                && NpcTechniqueService.enemy(npc, gojo) && npc.hasLineOfSight(gojo)) return gojo;

        var candidates = npc.level().getEntitiesOfClass(LivingEntity.class, npc.getBoundingBox().inflate(32),
                t -> NpcTechniqueService.enemy(npc, t) && (t == target || !(t instanceof JujutsuNpc n)
                        || !n.isGojo() || npc.hasLineOfSight(t)));
        var selected = candidates.stream().min(Comparator.<LivingEntity>comparingInt(t -> t instanceof JujutsuNpc ? 0 : 1)
                .thenComparingDouble(npc::distanceToSqr)).orElse(null);
        if (target != selected) {
            resetFootwork();
            reengageUntil = 0;
            target = selected;
        }
        return target;
    }

    private void resetFootwork() {
        if (escapingPurple || nextFootwork != 0) npc.getNavigation().stop();
        escapingPurple = false;
        nextEscapeStep = 0;
        nextFootwork = 0;
    }

    @Override public boolean canUse() {
        return !npc.isGojo() && (npc.isMegumi() && NpcCombatRules.lastResort(npc.getHealth(), npc.getMaxHealth()) || find() != null);
    }

    @Override public boolean canContinueToUse() {
        return !npc.isGojo() && (target != null && NpcTechniqueService.enemy(npc, target)
                && (npc.distanceToSqr(target) < 48 * 48 || escapingPurple || npc.level().getGameTime() < reengageUntil)
                || FugaService.casting(npc.getUUID()) || DomainService.npcChanting(npc));
    }

    @Override public boolean requiresUpdateEveryTick() { return true; }

    @Override public void start() {
        rareAt = Math.max(rareAt, npc.level().getGameTime() + NpcBattleRules.INITIAL_DELAY);
    }

    @Override public void tick() {
        if (CombatArtsService.hitStopped(npc) || npc.staggered()) {
            npc.getNavigation().stop();
            return;
        }
        if (npc.isMegumi() && NpcCombatRules.lastResort(npc.getHealth(), npc.getMaxHealth())) npc.becomeTrueSukuna();
        if (scan++ % 10 == 0 || target == null || !NpcTechniqueService.enemy(npc, target)) find();
        npc.setTarget(target);
        if (npc.summoningMahoraga() || DomainService.isCaptive(npc.getUUID())
                || DomainService.npcChanting(npc) || FugaService.casting(npc.getUUID())) {
            npc.getNavigation().stop();
            return;
        }
        if (target == null || BindingVowService.npcDecision(npc, target)) return;
        CombatArtsService.npcDefend(npc, target);
        npc.getLookControl().setLookAt(target, 30, 30);
        if (npc.punchKind() >= 0) {
            npc.getNavigation().stop();
            return;
        }
        if (NpcDomainService.spontaneous(npc) || SukunaCombatService.descend(npc, target)) return;

        long now = npc.level().getGameTime();
        double distance = npc.distanceToSqr(target);
        boolean visible = npc.hasLineOfSight(target);
        JujutsuNpc gojo = target instanceof JujutsuNpc n && n.isGojo() && visible ? n : null;
        if (gojo != null && NpcTechniqueService.protectedLastResort(gojo)) {
            evadePurple(gojo, now);
            return;
        }
        if (escapingPurple) {
            resetFootwork();
            // A visible opponent can now be farther than both NPCs' ordinary scan range.
            if (gojo != null && distance >= 32 * 32) reengageUntil = now + 400;
        }
        if (!visible || distance < 32 * 32) reengageUntil = 0;

        boolean infinity = gojo != null && WorldSlashService.activeInfinity(gojo);
        if (gojo != null && !infinity && counterOpening(gojo, distance, now)) return;
        if (NpcTactics.tick(npc, target)) return;

        if (now >= rareAt) {
            rareAt = now + NpcBattleRules.ROLL_INTERVAL;
            if (NpcBattleRules.fuga(npc.getRandom().nextInt(1000)) && FugaService.request(npc)) return;
            if (npc.isMegumi() && NpcBattleRules.mahoraga(npc.getRandom().nextInt(1000))
                    && SukunaCombatService.summon(npc, target)) return;
        }
        if (infinity && !CombatArtsService.amplification(npc)) {
            // Close for an amplified punch first. Between activations test the guard sparingly.
            if (distance <= 12 * 12 && now >= nextProbeAt
                    && CombatArtsService.amplificationCooldown(npc) > NpcAttackMotion.duration(0, 3)
                    && BindingVowService.kind(npc) == 0 && trySlash(now)) {
                nextProbeAt = now + INFINITY_PROBE_INTERVAL;
                return;
            }
            if (distance < 25) {
                circleInfinity(gojo, now);
                return;
            }
        } else if (!infinity && visible && distance <= 24 * 24 && trySlash(now)) {
            return;
        }
        if (distance > MELEE_RANGE_SQ || !visible) {
            npc.getNavigation().moveTo(target, 1.4);
            return;
        }
        if (now < ready) return;
        npc.getNavigation().stop();
        if (SukunaCombatService.punch(npc, target)) ready = now + NpcMeleeRules.INTERVAL;
    }

    private boolean trySlash(long now) {
        if (now < ready || now < nextSlashAt || !SukunaCombatService.startSlash(npc, target)) return false;
        npc.getNavigation().stop();
        nextSlashAt = now + SLASH_INTERVAL;
        ready = now + NpcMeleeRules.INTERVAL;
        return true;
    }

    private boolean counterOpening(JujutsuNpc gojo, double distance, long now) {
        if (now < ready || now < nextCounter || distance > 12 * 12 || CombatArtsService.amplification(npc)) return false;
        int kind = gojo.punchKind();
        boolean recovering = kind >= 0 && gojo.punchAge(0) > NpcAttackMotion.contact(gojo.comboStep(), kind);
        if ((!recovering && !gojo.staggered()) || !trySlash(now)) return false;
        npc.showTactic(3, 12);
        nextCounter = now + 40;
        return true;
    }

    private void circleInfinity(JujutsuNpc gojo, long now) {
        if (now < nextFootwork) return;
        nextFootwork = now + 15;
        Vec3 away = awayFrom(gojo);
        Vec3 center = new Vec3(gojo.getX(), npc.getY(), gojo.getZ());
        float turn = npc.getId() % 2 == 0 ? .85f : -.85f;
        if (moveOnGround(center.add(away.yRot(turn).scale(3.3)), 1.25)
                || moveOnGround(center.add(away.yRot(-turn).scale(3.3)), 1.25)) {
            npc.showTactic(1, 12);
        } else {
            npc.getNavigation().stop();
        }
    }

    private void evadePurple(JujutsuNpc gojo, long now) {
        escapingPurple = true;
        if (now < nextEscapeStep) return;
        nextEscapeStep = now + 12;
        npc.showTactic(JujutsuNpc.EVADE_PURPLE, 12);
        double safeDistance = DomainConfig.PURPLE_BLAST_RADIUS.get() + 2;
        if (npc.position().subtract(gojo.position()).horizontalDistanceSqr() >= safeDistance * safeDistance) {
            npc.getNavigation().stop();
            return;
        }
        Vec3 away = awayFrom(gojo);
        if (moveOnGround(npc.position().add(away.scale(9)), 1.5)) return;
        Vec3 detour = LandRandomPos.getPosAway(npc, 10, 4, gojo.position());
        if (detour == null || !moveOnGround(detour, 1.5)) npc.getNavigation().stop();
    }

    private Vec3 awayFrom(JujutsuNpc gojo) {
        Vec3 away = npc.position().subtract(gojo.position()).multiply(1, 0, 1);
        if (away.lengthSqr() < .001) return Vec3.directionFromRotation(0, npc.getYRot());
        return away.normalize();
    }

    private boolean moveOnGround(Vec3 destination, double speed) {
        var feet = BlockPos.containing(destination);
        if (!npc.level().hasChunkAt(feet) || !npc.level().getFluidState(feet).isEmpty()) return false;
        var path = npc.getNavigation().createPath(feet, 0);
        return path != null && path.canReach() && npc.getNavigation().moveTo(path, speed);
    }

    @Override public void stop() {
        resetFootwork();
        reengageUntil = 0;
        npc.descendingShrine(false);
        target = null;
        npc.setTarget(null);
        npc.getNavigation().stop();
    }
}
