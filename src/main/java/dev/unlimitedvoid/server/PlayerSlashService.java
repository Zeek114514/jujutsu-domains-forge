package dev.unlimitedvoid.server;

import dev.unlimitedvoid.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.util.*;

@Mod.EventBusSubscriber(modid=UnlimitedVoid.ID)
public final class PlayerSlashService {
    private record Slash(ServerPlayer owner,net.minecraft.server.level.ServerLevel level,LivingEntity target,Vec3 from,Vec3 to,boolean cleave,float power,long hit){}
    private static final Map<UUID,Slash> PENDING=new HashMap<>();
    private static String key(boolean cleave){return cleave?"uv_player_slash_x":"uv_player_slash_z";}
    public static int cooldown(ServerPlayer p,boolean cleave){return (int)Math.max(0,Math.min(cleave?40:20,p.getPersistentData().getLong(key(cleave))-p.level().getGameTime()));}
    public static boolean casting(ServerPlayer p){return PENDING.containsKey(p.getUUID());}
    public static boolean request(ServerPlayer p,boolean cleave){
        if(!TechniqueLoadoutService.sukuna(p)||!p.isAlive()||p.isSpectator()||WorldSlashService.preparing(p)||BindingVowService.blocked(p)||CursedToolCombat.nullified(p)||CombatArtsService.amplification(p)||DomainService.isCaptive(p.getUUID())||FugaService.casting(p.getUUID())||LimitlessService.hasActive(p.getUUID())||casting(p)||cooldown(p,cleave)>0)return false;
        var ability = cleave ? SukunaProgression.CLEAVE : SukunaProgression.DISMANTLE;
        if(!ProgressionService.unlocked(p,ability)){p.displayClientMessage(ProgressionService.fingerRequirement(ability),true);return false;}
        Vec3 from=p.getEyePosition(),end=from.add(p.getLookAngle().scale(cleave?4.5:24));
        // Stop at the last loaded sample before clipping: never load remote terrain.
        Vec3 to=from;for(double d=.25;d<=from.distanceTo(end);d+=.25){Vec3 point=from.add(p.getLookAngle().scale(d));if(!p.serverLevel().hasChunkAt(net.minecraft.core.BlockPos.containing(point)))break;to=point;}
        to=p.level().clip(new net.minecraft.world.level.ClipContext(from,to,net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,p)).getLocation();
        var hit=net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(p.level(),p,from,to,new AABB(from,to).inflate(.5),e->e instanceof LivingEntity l&&DomainService.fugaEligible(l,p));
        LivingEntity target=hit!=null&&hit.getEntity() instanceof LivingEntity l?l:null;if(cleave&&target==null){p.displayClientMessage(net.minecraft.network.chat.Component.literal("捌需要准星对准4.5格内的单位。"),true);return false;}if(hit!=null)to=hit.getLocation();
        if(!BindingVowService.allInArmed(p)&&!ProgressionService.spendSupport(p,cleave?16:8))return false;
        long now=p.level().getGameTime();PENDING.put(p.getUUID(),new Slash(p,p.serverLevel(),target,from,to,cleave,BindingVowService.consume(p,false),now+(cleave?8:6)));
        p.getPersistentData().putLong(key(cleave),now+(cleave?40:20));p.swing(net.minecraft.world.InteractionHand.MAIN_HAND,true);
        p.serverLevel().playSound(null,p.blockPosition(),DomainSounds.SLASH_WIND.get(),net.minecraft.sounds.SoundSource.PLAYERS,.45f,1.2f);TechniqueLoadoutService.sync(p);return true;
    }
    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent event){if(event.phase!=TickEvent.Phase.END)return;for(var s:List.copyOf(PENDING.values())){
        var p=s.owner;if(p.level()!=s.level||!p.isAlive()||p.isRemoved()||p.isSpectator()||!TechniqueLoadoutService.sukuna(p)||CursedToolCombat.nullified(p)||DomainService.isCaptive(p.getUUID())){PENDING.remove(p.getUUID());continue;}
        if(p.level().getGameTime()<s.hit)continue;PENDING.remove(p.getUUID());var t=s.target;
        Vec3 center=s.to,side=s.to.subtract(s.from).cross(new Vec3(0,1,0)).normalize();if(side.lengthSqr()<.1)side=new Vec3(1,0,0);Vec3 extent=side.scale(s.cleave?1.6:2.4).add(0,s.cleave?1.5:.8,0);
        dev.unlimitedvoid.network.DomainNetwork.npcSlash(p.serverLevel(),p.getUUID(),center.subtract(extent),center.add(extent),s.cleave);
        if(t!=null&&t.level()==p.level()&&DomainService.fugaEligible(t,p)&&t.getBoundingBox().getCenter().distanceToSqr(s.to)<(s.cleave?16:9)&&p.hasLineOfSight(t)&&(!s.cleave||p.distanceToSqr(t)<=4.5*4.5)){
            if(t.hurt(ShrineRules.source(p,s.cleave),(s.cleave?44:28)*s.power)){t.knockback(s.cleave?.5:.25,p.getX()-t.getX(),p.getZ()-t.getZ());p.serverLevel().playSound(null,t.blockPosition(),DomainSounds.SLASH_HIT.get(),net.minecraft.sounds.SoundSource.PLAYERS,.6f,1);}
        }
    }}
    @SubscribeEvent public static void stop(net.minecraftforge.event.server.ServerStoppingEvent event){PENDING.clear();}
    private PlayerSlashService(){}
}
