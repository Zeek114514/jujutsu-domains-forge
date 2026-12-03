package dev.unlimitedvoid.entity;
import dev.unlimitedvoid.*;
import dev.unlimitedvoid.server.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import java.util.*;

/** Only Gojo attacks monsters. True-form Sukuna outranks ordinary monsters for Shinjuku Gojo. */
public final class GojoCombatGoal extends Goal {
    private static final int COUNTER_COOLDOWN = 65;
    private static final int PURSUIT_WINDOW = 16;
    private static final double MELEE_REACH_SQR = NpcMeleeRules.REACH * NpcMeleeRules.REACH;
    private long counterReadyAt, pursueUntil;
    private final JujutsuNpc npc;private long ready,punchReady;private boolean engaged;private UUID duelFocus,duelSpent;private int scan;private LivingEntity target;
    public GojoCombatGoal(JujutsuNpc npc){this.npc=npc;setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK));}
    @Override public void start(){if(!engaged){ready=npc.level().getGameTime()+NpcMeleeRules.REMOTE_INTERVAL;engaged=true;}}
    @Override public boolean requiresUpdateEveryTick(){return true;}
    @Override public boolean canUse(){return npc.isGojo()&&(npc.awakeningBurstPending()||NpcCombatRules.lastResort(npc.getHealth(),npc.getMaxHealth())&&!npc.lastResortUsed()||find()!=null);}
    @Override public boolean canContinueToUse(){return npc.isGojo()&&(npc.awakeningBurstPending()||target!=null&&NpcTechniqueService.enemy(npc,target)&&npc.distanceToSqr(target)<48*48||NpcTechniqueService.casting(npc)||NpcCombatRules.lastResort(npc.getHealth(),npc.getMaxHealth())&&!npc.lastResortUsed());}
    private LivingEntity find(){
        var candidates=npc.level().getEntitiesOfClass(LivingEntity.class,npc.getBoundingBox().inflate(32),e->NpcTechniqueService.enemy(npc,e)&&npc.hasLineOfSight(e));
        candidates.sort(Comparator.<LivingEntity>comparingInt(e->npc.isShinjuku()&&NpcTechniqueService.trueSukuna(e)?0:1).thenComparingDouble(npc::distanceToSqr));
        LivingEntity next = candidates.isEmpty() ? null : candidates.get(0);
        if (target != next) endPursuit();
        return target = next;
    }
    @Override public void tick(){
        long now=npc.level().getGameTime();if(NpcTechniqueService.protectedLastResort(npc)){npc.getNavigation().stop();return;}
        if(CombatArtsService.hitStopped(npc)||npc.staggered()){npc.getNavigation().stop();return;}
        if(NpcCombatRules.lastResort(npc.getHealth(),npc.getMaxHealth())&&!npc.isAwakened())npc.awakenFromDanger();
        if(npc.awakeningBurstPending()){
            DomainService.dismissNpc(npc);npc.cancelPunch();NpcTechniqueService.cancel(npc);npc.getNavigation().stop();find();
            if(NpcTechniqueService.instantPurple(npc,target)){npc.clearAwakeningBurst();ready=now+LimitlessKind.PURPLE.cooldown;}return;
        }
        if(NpcCombatRules.lastResort(npc.getHealth(),npc.getMaxHealth())&&!npc.lastResortUsed()){
            DomainService.dismissNpc(npc);npc.cancelPunch();NpcTechniqueService.cancel(npc);npc.getNavigation().stop();
            if(NpcTechniqueService.start(npc,LimitlessKind.PURPLE,null,true))npc.markLastResort();return;
        }
        if(scan++%10==0||target==null||!NpcTechniqueService.enemy(npc,target))find();npc.setTarget(target);
        if(target==null)return;if(BindingVowService.npcDecision(npc,target))return;CombatArtsService.npcDefend(npc,target);if(DomainService.isCaptive(npc.getUUID())||DomainService.npcChanting(npc)){npc.getNavigation().stop();return;}if(npc.punchKind()>=0){npc.getNavigation().stop();return;}if(NpcDomainService.spontaneous(npc))return;boolean duel=npc.isShinjuku()&&NpcTechniqueService.trueSukuna(target);
        if(duel&&!target.getUUID().equals(duelFocus)){npc.cancelPunch();NpcTechniqueService.cancel(npc);ready=0;duelFocus=target.getUUID();}
        if(!duel)duelFocus=null;boolean opening=duel&&!target.getUUID().equals(duelSpent);
        npc.getLookControl().setLookAt(target,30,30);
        double distance=npc.distanceToSqr(target);boolean visible=npc.hasLineOfSight(target);
        if(NpcTechniqueService.detonating(npc)) {npc.getNavigation().stop();return;}
        if(opening){
            if(distance>1.8*1.8||!visible){npc.getNavigation().moveTo(target,1.65);return;}
            if(now>=ready&&!NpcTechniqueService.casting(npc)&&NpcTechniqueService.instantPurple(npc,target)){duelSpent=target.getUUID();ready=now+LimitlessKind.PURPLE.cooldown;punchReady=now+NpcMeleeRules.INTERVAL;return;}
        }
        if (!opening && target instanceof JujutsuNpc opponent && !opponent.isGojo()
                && counterSukuna(opponent, now, distance, visible)) return;
        if(!opening&&NpcTactics.tick(npc,target))return;
        if(distance>NpcMeleeRules.REACH*NpcMeleeRules.REACH||!visible){
            npc.getNavigation().moveTo(target,1.35);
            if(!opening&&distance>36&&distance<24*24&&visible&&now>=ready&&now>=punchReady&&!NpcTechniqueService.casting(npc))tryRemote(now);
            return;
        }
        npc.getNavigation().stop();
        if(now<punchReady||NpcTechniqueService.charging(npc)||npc.punchKind()>=0)return;
        if(!opening&&npc.nextComboStep()==0&&now>=ready&&!NpcTechniqueService.casting(npc)&&tryRemote(now))return;
        var kind=npc.isAwakened()&&npc.nextComboStep()==2?LimitlessKind.RED:LimitlessKind.BLUE;
        if(NpcMeleeService.start(npc,target,kind))punchReady=now+NpcMeleeRules.INTERVAL;
    }
    private boolean tryRemote(long now){
        punchReady=now+NpcMeleeRules.INTERVAL;
        if(NpcMeleeRules.preferPunch(npc.getRandom().nextInt(100)))return false;
        var kind=NpcCombatRules.choose(npc.isAwakened(),npc.getRandom().nextInt(100));
        if(NpcTechniqueService.start(npc,kind,target,false)){ready=now+Math.max(NpcMeleeRules.REMOTE_INTERVAL,kind.cooldown);return true;}return false;
    }

    private boolean counterSukuna(JujutsuNpc sukuna, long now, double distanceSqr, boolean visible) {
        if (!visible || !npc.onGround() || distanceSqr > 100 || NpcTechniqueService.charging(npc)) {
            endPursuit();
            return false;
        }
        if (pursueUntil > 0 && now >= pursueUntil) endPursuit();
        if (pursueUntil == 0) {
            if (now < counterReadyAt) return false;
            // Amplification lets Sukuna's punches through Infinity. Red makes room to reset.
            if (npc.isAwakened() && CombatArtsService.amplification(sukuna)
                    && distanceSqr <= MELEE_REACH_SQR && now >= punchReady
                    && !BindingVowService.blocked(npc) && !CombatArtsService.amplification(npc)
                    && NpcMeleeService.start(npc, sukuna, LimitlessKind.RED)) {
                npc.getNavigation().stop();
                punchReady = now + NpcMeleeRules.INTERVAL;
                counterReadyAt = now + COUNTER_COOLDOWN;
                return true;
            }
            // Commit only after the cut has passed its contact frame or the summon pose is visible.
            int strike = sukuna.punchKind();
            boolean recoveringSlash = strike >= 3 && distanceSqr <= 49
                    && sukuna.punchAge(0) > NpcAttackMotion.contact(sukuna.comboStep(), strike);
            if (!recoveringSlash && !sukuna.summoningMahoraga()) return false;
            counterReadyAt = now + COUNTER_COOLDOWN;
            if (distanceSqr > MELEE_REACH_SQR) {
                var path = npc.getNavigation().createPath(sukuna, 0);
                if (path == null || !path.canReach() || !npc.getNavigation().moveTo(path, 1.65)) return false;
            }
            npc.tacticUntil = 0;
            pursueUntil = now + PURSUIT_WINDOW;
            npc.showTactic(3, PURSUIT_WINDOW);
        }
        if (distanceSqr > MELEE_REACH_SQR) {
            if (!npc.getNavigation().isDone()) return true;
            endPursuit();
            return false;
        }
        npc.getNavigation().stop();
        if (now < punchReady) return true;
        endPursuit();
        if (!NpcMeleeService.start(npc, sukuna, LimitlessKind.BLUE)) return false;
        punchReady = now + NpcMeleeRules.INTERVAL;
        return true;
    }

    private void endPursuit() {
        if (pursueUntil == 0) return;
        pursueUntil = 0;
        npc.getNavigation().stop();
        npc.showTactic(0, 0);
    }

    @Override public void stop(){endPursuit();target=null;npc.setTarget(null);npc.getNavigation().stop();}
}
