package dev.unlimitedvoid.server;

import dev.unlimitedvoid.*;
import dev.unlimitedvoid.entity.JujutsuNpc;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.*;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import java.util.*;

/** Timed server authority. Visual status uses vanilla synchronized effects. */
@Mod.EventBusSubscriber(modid=UnlimitedVoid.ID)
public final class CombatArtsService {
    private record Guard(LivingEntity owner,ServerLevel level,Vec3 anchor,long end,float strength){}
    private static final Map<UUID,Guard> GUARDS=new LinkedHashMap<>();
    private record Pending(DamageSource source,LivingEntity attacker,long at){}
    private static final Map<UUID,Pending> FLASHES=new HashMap<>();
    private record Recoil(LivingEntity target,Vec3 velocity,long at){}
    private static final Map<UUID,Recoil> RECOILS=new HashMap<>();
    private static final class Visible {final LivingEntity entity;final Set<net.minecraft.world.effect.MobEffect> effects=new HashSet<>();Visible(LivingEntity e){entity=e;}}
    private static final Map<UUID,Visible> VISIBLE=new HashMap<>();
    public static boolean amplification(LivingEntity e){return e.isAlive()&&e.hasEffect(CursedToolEffects.AMPLIFICATION.get())&&!CursedToolCombat.nullified(e);}
    public static long amplificationCooldown(LivingEntity e) {
        return Math.max(0L, e.getPersistentData().getLong("uv_amp_ready") - e.level().getGameTime());
    }
    public static boolean hitStopped(LivingEntity e){return e.getPersistentData().getLong("uv_hitstop")>e.level().getGameTime();}
    private static void effect(LivingEntity e,net.minecraft.world.effect.MobEffect effect,int ticks){effect(e,effect,ticks,0);}
    private static void effect(LivingEntity e,net.minecraft.world.effect.MobEffect effect,int ticks,int amplifier){var instance=new MobEffectInstance(effect,ticks,amplifier,false,false,false);e.addEffect(instance);VISIBLE.computeIfAbsent(e.getUUID(),id->new Visible(e)).effects.add(effect);if(e.level() instanceof ServerLevel level)level.getChunkSource().broadcastAndSend(e,new net.minecraft.network.protocol.game.ClientboundUpdateMobEffectPacket(e.getId(),instance));}
    private static void removeEffect(LivingEntity e,net.minecraft.world.effect.MobEffect effect){e.removeEffect(effect);var visible=VISIBLE.get(e.getUUID());if(visible!=null){visible.effects.remove(effect);if(visible.effects.isEmpty())VISIBLE.remove(e.getUUID());}if(e.level() instanceof ServerLevel level)level.getChunkSource().broadcastAndSend(e,new net.minecraft.network.protocol.game.ClientboundRemoveMobEffectPacket(e.getId(),effect));}
    public static boolean amplify(LivingEntity e){
        if(BindingVowService.blocked(e)||e.level().isClientSide||!e.isAlive()||e.isSpectator()||CursedToolCombat.nullified(e)||DomainService.isCaptive(e.getUUID())||amplificationCooldown(e)>0)return false;
        if(e instanceof ServerPlayer p&&(LimitlessService.hasActive(p.getUUID())||FugaService.casting(p.getUUID())||DomainService.snapshot(p).stream().anyMatch(d->d.owner().equals(p.getUUID())&&d.closing()<0&&d.age()<DomainTimeline.formed(d.kind()))))return false;
        if(e instanceof JujutsuNpc n&&(NpcTechniqueService.casting(n)||FugaService.casting(n.getUUID())||DomainService.npcChanting(n)))return false;
        if(e instanceof ServerPlayer p&&!ProgressionService.spendSupport(p,15))return false;
        effect(e,CursedToolEffects.AMPLIFICATION.get(),60);e.getPersistentData().putLong("uv_amp_ready",e.level().getGameTime()+180);return true;
    }
    public static void stopAmplification(LivingEntity e){if(e.hasEffect(CursedToolEffects.AMPLIFICATION.get()))removeEffect(e,CursedToolEffects.AMPLIFICATION.get());}
    public static boolean simple(LivingEntity e){
        if(BindingVowService.blocked(e)||!(e.level() instanceof ServerLevel level)||!e.isAlive()||e.isSpectator()||CursedToolCombat.nullified(e)||level.getGameTime()<e.getPersistentData().getLong("uv_simple_ready")||GUARDS.size()>=64)return false;
        if(e instanceof ServerPlayer p&&!ProgressionService.spendSupport(p,20))return false;
        GUARDS.put(e.getUUID(),new Guard(e,level,e.position(),level.getGameTime()+160,96));effect(e,CursedToolEffects.SIMPLE_DOMAIN.get(),160);
        e.getPersistentData().putLong("uv_simple_ready",level.getGameTime()+400);DomainService.releaseDefense(e.getUUID());return true;
    }
    private static boolean valid(Guard g){return g.owner.isAlive()&&!g.owner.isRemoved()&&!g.owner.isSpectator()&&g.owner.hasEffect(CursedToolEffects.SIMPLE_DOMAIN.get())&&g.owner.level()==g.level&&g.end>g.level.getGameTime()&&g.owner.position().distanceToSqr(g.anchor)<=1.44&&!CursedToolCombat.nullified(g.owner);}
    public static boolean guarded(LivingEntity e){return GUARDS.values().stream().anyMatch(g->valid(g)&&e.level()==g.level&&(g.owner==e||g.owner.isAlliedTo(e)||Boolean.FALSE.equals(NpcControlService.teamEnemy(g.owner,e)))&&e.position().distanceToSqr(g.anchor)<=16);}
    /** Called only by domain sure-hit resolution; ordinary melee and projectiles pass through. */
    public static boolean absorb(LivingEntity e,float amount){
        for(var g:List.copyOf(GUARDS.values()))if(valid(g)&&e.level()==g.level&&(g.owner==e||g.owner.isAlliedTo(e)||Boolean.FALSE.equals(NpcControlService.teamEnemy(g.owner,e)))&&e.position().distanceToSqr(g.anchor)<=16){
            float remaining=g.strength-Math.max(1,amount);if(remaining<=0){GUARDS.remove(g.owner.getUUID());removeEffect(g.owner,CursedToolEffects.SIMPLE_DOMAIN.get());}
            else GUARDS.put(g.owner.getUUID(),new Guard(g.owner,g.level,g.anchor,g.end,remaining));return true;
        }return false;
    }
    public static void stopSimple(LivingEntity e){if(GUARDS.remove(e.getUUID())!=null||e.hasEffect(CursedToolEffects.SIMPLE_DOMAIN.get()))removeEffect(e,CursedToolEffects.SIMPLE_DOMAIN.get());}
    public static void cleanup(LivingEntity e){stopSimple(e);stopAmplification(e);FLASHES.remove(e.getUUID());RECOILS.remove(e.getUUID());}
    public static void npcDefend(JujutsuNpc npc,LivingEntity target){
        boolean amplified = amplification(npc);
        if (amplified && (target == null || npc.distanceToSqr(target) > 64)) {
            stopAmplification(npc);
        } else if (!npc.isGojo() && target instanceof JujutsuNpc gojo && gojo.isGojo()
                && npc.hasLineOfSight(gojo)) {
            boolean needsContact = NpcInfinity.active(gojo) && !NpcTechniqueService.protectedLastResort(gojo);
            if (amplified && !needsContact && npc.punchKind() < 0) {
                stopAmplification(npc);
            } else if (!amplified && needsContact && npc.distanceToSqr(gojo) < 25 && npc.punchKind() < 3) {
                amplify(npc);
            }
        }
        if(npc.getHealth()<npc.getMaxHealth()*.6&&DomainService.enemyField(npc)&&!guarded(npc))simple(npc);
    }
    @SubscribeEvent public static void tick(LivingEvent.LivingTickEvent event){
        var e=event.getEntity();if(e.level().isClientSide)return;
        var g=GUARDS.get(e.getUUID());if(g!=null&&!valid(g))stopSimple(e);
        if(CursedToolCombat.nullified(e))cleanup(e);
        if(hitStopped(e)){e.setDeltaMovement(Vec3.ZERO);if(e instanceof net.minecraft.world.entity.Mob m)m.getNavigation().stop();}
        var recoil=RECOILS.get(e.getUUID());if(recoil!=null&&e.level().getGameTime()>=recoil.at){RECOILS.remove(e.getUUID());e.setDeltaMovement(recoil.velocity);e.hurtMarked=true;}
        if(e.tickCount%4==0&&e.level() instanceof ServerLevel level){
            if(amplification(e))for(int i=0;i<8;i++){double a=i*Math.PI/4+e.tickCount*.12;level.sendParticles(new DustParticleOptions(new org.joml.Vector3f(.45f,.44f,.60f),.7f),e.getX()+Math.cos(a)*.45,e.getY()+.3+(i%4)*.42,e.getZ()+Math.sin(a)*.45,1,0,0,0,0);}
            if(g!=null&&valid(g))for(int i=0;i<32;i++){double a=i*Math.PI/16;level.sendParticles(new DustParticleOptions(new org.joml.Vector3f(.55f,.87f,1),.65f),g.anchor.x+Math.cos(a)*4,g.anchor.y+.08,g.anchor.z+Math.sin(a)*4,1,0,0,0,0);}
        }
        var pending=FLASHES.get(e.getUUID());if(pending!=null&&pending.at<e.level().getGameTime()-1)FLASHES.remove(e.getUUID());
    }
    private static boolean physical(DamageSource s,LivingEntity target){return s.getEntity() instanceof LivingEntity a&&s.getDirectEntity()==a&&a.distanceToSqr(target)<=4.5*4.5&&!a.getPersistentData().getBoolean("uv_slash_damage")&&(s.is(DamageTypes.PLAYER_ATTACK)||s.is(DamageTypes.MOB_ATTACK))&&(!(a instanceof JujutsuNpc n)||n.punchKind()<3);}
    @SubscribeEvent public static void windup(net.minecraftforge.event.entity.player.AttackEntityEvent e){if(!e.getEntity().level().isClientSide&&e.getEntity().getAttackStrengthScale(.5f)>=.9f)e.getEntity().getPersistentData().putLong("uv_full_swing",e.getEntity().level().getGameTime());}
    @SubscribeEvent(priority=EventPriority.LOW) public static void prepareFlash(LivingHurtEvent event){
        var victim=event.getEntity();var s=event.getSource();if(victim.level().isClientSide||event.getAmount()<=0||!physical(s,victim))return;
        var a=(LivingEntity)s.getEntity();if(!(a instanceof JujutsuNpc||a instanceof net.minecraft.world.entity.player.Player))return;
        event.setAmount(event.getAmount()*BlackFlashRules.attack(BlackFlashRules.stage(a)));
        boolean primed=a.getPersistentData().getLong("uv_flash_demo")>a.level().getGameTime();
        if(!primed&&a instanceof net.minecraft.world.entity.player.Player p&&p.getAttackStrengthScale(.5f)<.9f&&p.getPersistentData().getLong("uv_full_swing")!=p.level().getGameTime())return;
        if(a.level().getGameTime()<a.getPersistentData().getLong("uv_flash_ready"))return;
        if(!primed&&a.getRandom().nextInt(100)>=BlackFlashRules.chance(BlackFlashRules.stage(a)))return;
        a.getPersistentData().remove("uv_flash_demo");event.setAmount(event.getAmount()*2.5f);FLASHES.put(victim.getUUID(),new Pending(s,a,a.level().getGameTime()));
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void landedFlash(LivingDamageEvent event){
        var v=event.getEntity();var f=FLASHES.get(v.getUUID());if(v.level().isClientSide||f==null||f.source!=event.getSource()||event.getAmount()<=0)return;FLASHES.remove(v.getUUID());
        var a=f.attacker;long now=a.level().getGameTime();a.getPersistentData().putLong("uv_flash_ready",now+BlackFlashRules.COOLDOWN);a.getPersistentData().putLong("uv_hitstop",now+3);v.getPersistentData().putLong("uv_hitstop",now+3);
        int stage=Math.min(BlackFlashRules.MAX_STAGE,BlackFlashRules.stage(a)+1);
        effect(a,CursedToolEffects.BLACK_FLASH_FOCUS.get(),BlackFlashRules.WINDOW,stage-1);effect(v,CursedToolEffects.BLACK_FLASH_IMPACT.get(),BlackFlashRules.IMPACT);
        if(a instanceof JujutsuNpc trained&&trained.canReverse())trained.recoverReverseCircuit(stage);
        Vec3 center=v.getBoundingBox().getCenter(),eye=a.getEyePosition(),direction=center.subtract(eye).normalize();if(direction.lengthSqr()<.5)direction=a.getLookAngle();
        Vec3 aimed=v.getBoundingBox().contains(eye)?null:v.getBoundingBox().clip(eye,eye.add(a.getLookAngle().scale(4.6))).orElse(null);
        Vec3 contact;
        if(aimed!=null){direction=a.getLookAngle();contact=aimed.subtract(direction.scale(.025));}
        else contact=v.getBoundingBox().clip(eye,center).orElse(v.getBoundingBox().clip(center.subtract(direction.scale(v.getBbHeight()+v.getBbWidth()+2)),center).orElse(center)).subtract(direction.scale(.025));
        dev.unlimitedvoid.network.CombatArtsNetwork.flash(v,contact,direction,now^a.getUUID().getLeastSignificantBits(),stage);
        if(a.level() instanceof ServerLevel level){Vec3 p=contact;for(int i=0;i<6;i++)level.sendParticles(new DustParticleOptions(new org.joml.Vector3f(i%2==0?.75f:.015f,.005f,.02f),.45f),p.x,p.y,p.z,1,.14,.14,.14,.015);level.playSound(null,v.blockPosition(),DomainSounds.BLACK_FLASH.get(),net.minecraft.sounds.SoundSource.PLAYERS,DomainSounds.gain(.85f),1);}
        if(v instanceof JujutsuNpc n)n.stagger(true);
        Vec3 away=v.position().subtract(a.position()).multiply(1,0,1).normalize();RECOILS.put(v.getUUID(),new Recoil(v,away.scale(.75).add(0,.18,0),now+3));v.hurtMarked=true;
    }
    @SubscribeEvent public static void death(LivingDeathEvent e){cleanup(e.getEntity());}
    @SubscribeEvent public static void logout(net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent e){cleanup(e.getEntity());}
    @SubscribeEvent public static void prune(net.minecraftforge.event.TickEvent.ServerTickEvent e){if(e.phase==net.minecraftforge.event.TickEvent.Phase.END){for(var g:List.copyOf(GUARDS.values()))if(!valid(g))stopSimple(g.owner);FLASHES.values().removeIf(p->p.at<p.attacker.level().getGameTime()-2);RECOILS.values().removeIf(p->p.target.isRemoved()||!p.target.isAlive());for(var visible:List.copyOf(VISIBLE.values()))for(var effect:List.copyOf(visible.effects))if(visible.entity.isRemoved()||!visible.entity.isAlive()||!visible.entity.hasEffect(effect))removeEffect(visible.entity,effect);}}
    @SubscribeEvent public static void join(net.minecraftforge.event.entity.EntityJoinLevelEvent e){if(!e.getLevel().isClientSide&&e.getEntity() instanceof LivingEntity living){living.removeEffect(CursedToolEffects.SIMPLE_DOMAIN.get());living.removeEffect(CursedToolEffects.AMPLIFICATION.get());living.getPersistentData().remove("uv_hitstop");}}
    @SubscribeEvent public static void stop(net.minecraftforge.event.server.ServerStoppingEvent e){for(var g:List.copyOf(GUARDS.values()))g.owner.removeEffect(CursedToolEffects.SIMPLE_DOMAIN.get());GUARDS.clear();FLASHES.clear();RECOILS.clear();VISIBLE.clear();}
}
