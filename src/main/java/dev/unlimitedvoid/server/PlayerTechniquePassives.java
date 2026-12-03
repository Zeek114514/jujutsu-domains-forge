package dev.unlimitedvoid.server;

import dev.unlimitedvoid.*;
import dev.unlimitedvoid.entity.MahoragaEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=UnlimitedVoid.ID)
public final class PlayerTechniquePassives {
    public static boolean infinity(ServerPlayer p){return TechniqueLoadoutService.gojo(p)&&TechniqueLoadoutService.passives(p)&&DomainConfig.GOJO_INFINITY.get();}
    private static void spark(ServerPlayer p,Vec3 point){p.serverLevel().sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD,point.x,point.y,point.z,2,.08,.08,.08,.005);}
    @SubscribeEvent public static void attack(LivingAttackEvent event){
        if(!(event.getEntity() instanceof ServerPlayer p)||!infinity(p))return;var s=event.getSource();
        if(s.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)||CursedToolCombat.spearContact(s,p))return;
        if(s.is(net.minecraft.tags.DamageTypeTags.IS_PROJECTILE)||s.is(DamageTypes.PLAYER_ATTACK)||s.is(DamageTypes.MOB_ATTACK)||s.is(MissionStation.RUSH)||s.is(DamageTypes.MOB_ATTACK_NO_AGGRO)||s.is(CursedToolCombat.SOUL_CUT)){
            if(s.getEntity() instanceof MahoragaEntity m){if(m.adaptation(MahoragaRules.Kind.INFINITY)>=4)return;m.observe(MahoragaRules.Kind.INFINITY);}
            if(s.getEntity() instanceof LivingEntity a&&s.getDirectEntity()==a&&CombatArtsService.amplification(a)&&a.distanceToSqr(p)<=4.5*4.5)return;
            event.setCanceled(true);spark(p,p.getBoundingBox().getCenter());
        }
    }
    @SubscribeEvent public static void projectile(ProjectileImpactEvent e){if(e.getRayTraceResult() instanceof net.minecraft.world.phys.EntityHitResult h&&h.getEntity() instanceof ServerPlayer p&&infinity(p)&&e.getProjectile().getOwner()!=p){e.setCanceled(true);e.getProjectile().setDeltaMovement(Vec3.ZERO);spark(p,h.getLocation());}}
    @SubscribeEvent(priority=EventPriority.HIGH) public static void damage(LivingHurtEvent event){if(event.getSource().getEntity() instanceof ServerPlayer p&&TechniqueLoadoutService.sukuna(p)&&TechniqueLoadoutService.passives(p)&&ProgressionService.unlocked(p,SukunaProgression.REINFORCEMENT)&&event.getSource().is(DamageTypes.PLAYER_ATTACK)&&event.getSource().getDirectEntity()==p)event.setAmount(event.getAmount()*1.2f);}
    @SubscribeEvent public static void damaged(LivingDamageEvent e){if(e.getEntity() instanceof ServerPlayer p&&e.getAmount()>0)p.getPersistentData().putLong("uv_player_reverse_ready",p.level().getGameTime()+60);}
    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent event){
        if(event.phase!=TickEvent.Phase.END||!(event.player instanceof ServerPlayer p)||!TechniqueLoadoutService.passives(p))return;
        if(infinity(p)){
            var shield=p.getBoundingBox().inflate(.65);int checked=0;
            for(var projectile:p.level().getEntitiesOfClass(Projectile.class,p.getBoundingBox().inflate(4))){if(checked++>=32)break;if(projectile.getOwner()==p)continue;Vec3 velocity=projectile.getDeltaMovement(),start=projectile.position();if(velocity.lengthSqr()<.000001)continue;var hit=shield.clip(start,start.add(velocity.scale(4)));if(shield.contains(start))projectile.setDeltaMovement(Vec3.ZERO);else if(hit.isPresent()){double allowed=Math.max(0,start.distanceTo(hit.get())-.08)*.22;if(velocity.length()>allowed)projectile.setDeltaMovement(velocity.normalize().scale(allowed));}}
        }
        // Reverse healing does not repeatedly issue insufficient-energy messages.
        if(p.tickCount%20==0&&p.getHealth()<p.getMaxHealth()&&p.level().getGameTime()>=p.getPersistentData().getLong("uv_player_reverse_ready")&&TechniqueLoadoutService.reverseUnlocked(p)&&
           (p.getAbilities().instabuild||!DomainConfig.SURVIVAL_PROGRESSION.get()||ProgressionService.data(p).getFloat("Energy")>=TechniqueLoadoutService.cost(p,3))&&ProgressionService.spendSupport(p,3)){
            p.heal(1);p.serverLevel().sendParticles(net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER,p.getX(),p.getY()+1,p.getZ(),4,.3,.5,.3,.01);
        }
    }
    private PlayerTechniquePassives(){}
}
