package dev.unlimitedvoid.server;

import dev.unlimitedvoid.*;
import dev.unlimitedvoid.entity.JujutsuNpc;
import dev.unlimitedvoid.network.CombatArtsNetwork;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.network.chat.Component;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import java.util.*;

/** One-shot contracts. Buffs are captured by accepted casts, never by later hits. */
@Mod.EventBusSubscriber(modid=UnlimitedVoid.ID)
public final class BindingVowService {
    private record Contract(LivingEntity owner,int kind,long ready,long expiry,net.minecraft.world.phys.Vec3 anchor){}
    private static final Map<UUID,Contract> ARMED=new HashMap<>();
    private static final String BURN="uv_vow_burn",COOLDOWN="uv_vow_ready",NPC_ENERGY="uv_vow_reserve";
    public static int kind(LivingEntity e){var c=ARMED.get(e.getUUID());return valid(c)?c.kind:0;}
    private static boolean valid(Contract c){return c!=null&&c.owner.isAlive()&&!c.owner.isRemoved()&&c.owner.level().getGameTime()<c.expiry;}
    public static boolean preparing(LivingEntity e){var c=ARMED.get(e.getUUID());return valid(c)&&e.level().getGameTime()<c.ready;}
    public static int burnout(LivingEntity e){return (int)Math.max(0,Math.min(WorldSlashRules.BURNOUT,e.getPersistentData().getLong(BURN)-e.level().getGameTime()));}
    static void worldSlashBurnout(ServerPlayer player) {
        ProgressionService.data(player).putFloat("Energy",0);
        cancel(player);
        player.getPersistentData().putLong(BURN,player.level().getGameTime()+WorldSlashRules.BURNOUT);
        CombatArtsService.stopAmplification(player);
        sync(player);
        ProgressionService.sync(player,false);
        TechniqueLoadoutService.sync(player);
    }
    public static boolean blocked(LivingEntity e){return burnout(e)>0||preparing(e);}
    public static float energy(LivingEntity e){float value=e instanceof ServerPlayer p?ProgressionService.data(p).getFloat("Energy"):e.getPersistentData().contains(NPC_ENERGY)?e.getPersistentData().getFloat(NPC_ENERGY):100;return Float.isFinite(value)?Math.max(0,Math.min(maximum(e),value)):0;}
    private static float maximum(LivingEntity e){return e instanceof ServerPlayer p?ProgressionRules.maximum(ProgressionService.xp(p)):100;}
    public static boolean allInArmed(LivingEntity e){return kind(e)==BindingVowRules.ALL_IN;}
    private static boolean busy(LivingEntity e){return LimitlessService.hasActive(e.getUUID())||FugaService.casting(e.getUUID())||DomainService.ownsDomain(e)||e instanceof ServerPlayer p&&(PlayerSlashService.casting(p)||WorldSlashService.preparing(p))||CombatArtsService.amplification(e)||e instanceof JujutsuNpc n&&(n.punchKind()>=0||n.summoningMahoraga()||NpcTechniqueService.casting(n));}
    public static boolean arm(LivingEntity e,int kind){
        if(e.level().isClientSide||!e.isAlive()||e.isSpectator()||kind<1||kind>3||blocked(e)||kind(e)!=0||busy(e)||CursedToolCombat.nullified(e)||DomainService.isCaptive(e.getUUID())||e.level().getGameTime()<e.getPersistentData().getLong(COOLDOWN))return false;
        if(kind==BindingVowRules.ALL_IN&&energy(e)<BindingVowRules.MIN_ENERGY)return false;
        long now=e.level().getGameTime(),ready=now+(kind==BindingVowRules.PUBLIC?BindingVowRules.PREPARE:0);
        ARMED.put(e.getUUID(),new Contract(e,kind,ready,ready+BindingVowRules.WINDOW,e.position()));
        e.getPersistentData().putLong(COOLDOWN,now+BindingVowRules.COOLDOWN);
        if(e instanceof JujutsuNpc n){n.getNavigation().stop();n.cancelPunch();}
        announce(e,e.getDisplayName().getString()+"订立束缚：【"+BindingVowRules.name(kind)+"】"+(kind==BindingVowRules.PUBLIC?"，准备2秒，下一术式增强":""));
        sync(e);return true;
    }
    public static void cancel(LivingEntity e){ARMED.remove(e.getUUID());sync(e);}
    public static float consume(LivingEntity e,boolean domain){
        var c=ARMED.get(e.getUUID());if(!valid(c)||preparing(e)||c.kind==BindingVowRules.COMPACT&&!domain||c.kind!=BindingVowRules.COMPACT&&domain)return 1;
        ARMED.remove(e.getUUID());float power=1;
        if(c.kind==BindingVowRules.PUBLIC)power=BindingVowRules.PUBLIC_POWER;
        if(c.kind==BindingVowRules.COMPACT)power=BindingVowRules.COMPACT_POWER;
        if(c.kind==BindingVowRules.ALL_IN){
            power=BindingVowRules.allInPower(energy(e),maximum(e));
            if(e instanceof ServerPlayer p)ProgressionService.data(p).putFloat("Energy",0);else e.getPersistentData().putFloat(NPC_ENERGY,0);
            e.getPersistentData().putLong(BURN,e.level().getGameTime()+BindingVowRules.BURNOUT);
            CombatArtsService.stopAmplification(e);
        }
        sync(e);return power;
    }
    public static boolean compact(LivingEntity e){return kind(e)==BindingVowRules.COMPACT;}
    private static void announce(LivingEntity e,String message){if(e.level() instanceof ServerLevel l)for(var p:l.players())if(p.distanceToSqr(e)<=48*48)p.displayClientMessage(Component.literal(message),false);}
    public static void sync(LivingEntity e){if(e instanceof ServerPlayer p){var c=ARMED.get(e.getUUID());long now=e.level().getGameTime();CombatArtsNetwork.vowStatus(p,kind(e),preparing(e)?(int)(c.ready-now):0,valid(c)?(int)(c.expiry-now):0,burnout(e),(int)Math.max(0,Math.min(600,e.getPersistentData().getLong(COOLDOWN)-now)));}}
    public static boolean npcDecision(JujutsuNpc n,LivingEntity target){
        if(preparing(n))return true;
        if(n.level().getGameTime()<n.getPersistentData().getLong("uv_vow_roll"))return false;
        n.getPersistentData().putLong("uv_vow_roll",n.level().getGameTime()+120);
        if(kind(n)!=0||target==null||n.distanceToSqr(target)<36)return false;
        int roll=n.getRandom().nextInt(100);
        return (n.getHealth()<n.getMaxHealth()*.25f&&roll<25&&arm(n,BindingVowRules.ALL_IN))||(roll<10&&arm(n,BindingVowRules.PUBLIC));
    }
    public static void npcCompact(JujutsuNpc n){if(kind(n)==0&&n.getTarget()!=null&&n.distanceToSqr(n.getTarget())<36&&n.getRandom().nextInt(100)<25)arm(n,BindingVowRules.COMPACT);}
    @SubscribeEvent public static void tick(LivingEvent.LivingTickEvent event){
        var e=event.getEntity();if(e.level().isClientSide)return;var c=ARMED.get(e.getUUID());
        if(c!=null&&(!valid(c)||e.isSpectator()||CursedToolCombat.nullified(e)||DomainService.isCaptive(e.getUUID())))cancel(e);
        else if(preparing(e)){
            if(e.position().distanceToSqr(c.anchor)>.25){cancel(e);return;}
            e.setDeltaMovement(0,e.getDeltaMovement().y,0);if(e instanceof Mob m)m.getNavigation().stop();
            e.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN,3,9,false,false));
            if(e.tickCount%4==0&&e.level() instanceof ServerLevel l)l.sendParticles(ParticleTypes.ENCHANT,e.getX(),e.getY()+1,e.getZ(),10,.5,.6,.5,.2);
        }
        if(e.tickCount%20==0){if(e instanceof JujutsuNpc&&burnout(e)==0)e.getPersistentData().putFloat(NPC_ENERGY,Math.min(100,energy(e)+2));if(e instanceof ServerPlayer)sync(e);}
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void hurt(LivingDamageEvent event){if(event.getAmount()>0&&preparing(event.getEntity())){announce(event.getEntity(),"公开术式被打断，束缚进入冷却。");cancel(event.getEntity());}}
    @SubscribeEvent public static void death(LivingDeathEvent event){cancel(event.getEntity());}
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event){cancel(event.getEntity());}
    @SubscribeEvent public static void changeDimension(PlayerEvent.PlayerChangedDimensionEvent event){cancel(event.getEntity());}
    @SubscribeEvent public static void clone(PlayerEvent.Clone event){
        long deadline=event.getOriginal().getPersistentData().getLong(BURN);
        if (deadline > event.getEntity().level().getGameTime()) event.getEntity().getPersistentData().putLong(BURN,deadline);
    }
    @SubscribeEvent public static void prune(net.minecraftforge.event.TickEvent.ServerTickEvent e){if(e.phase==net.minecraftforge.event.TickEvent.Phase.END)ARMED.values().removeIf(c->!valid(c));}
    @SubscribeEvent public static void stop(net.minecraftforge.event.server.ServerStoppingEvent e){ARMED.clear();}
    private BindingVowService(){}
}
