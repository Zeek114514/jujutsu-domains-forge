package dev.unlimitedvoid.server;

import dev.unlimitedvoid.*;
import dev.unlimitedvoid.entity.*;
import dev.unlimitedvoid.network.CombatArtsNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.server.ServerLifecycleHooks;
import java.util.*;

/** Owns only newly spawned combatants. Does not overwrite existing NPCs or global config. */
@Mod.EventBusSubscriber(modid=UnlimitedVoid.ID)
public final class ArenaService {
    private static final Map<UUID,Session> SESSIONS=new LinkedHashMap<>();
    private static final class Score {final Mob mob;final int team;final String name;float damage;int kills;Score(Mob mob,int team,String name){this.mob=mob;this.team=team;this.name=name;}}
    private static final class Session {final UUID owner;final ServerLevel level;final Vec3 center;final boolean terrain;final long start;final Map<UUID,Score> actors=new LinkedHashMap<>();String result="";long finishedAt=-1;boolean shinjukuMusic;Session(ServerPlayer p,Vec3 c,boolean t){owner=p.getUUID();level=p.serverLevel();center=c;terrain=t;start=level.getGameTime();}}
    public static List<EntityType<? extends Mob>> types(){return List.of(DomainEntities.STUDENT_GOJO.get(),DomainEntities.AWAKENED_GOJO.get(),DomainEntities.SHINJUKU_GOJO.get(),DomainEntities.SUKUNA_16.get(),DomainEntities.MEGUMI_SUKUNA.get(),DomainEntities.TRUE_SUKUNA.get(),DomainEntities.TOJI.get(),DomainEntities.RAMPAGING_TOJI.get(),DomainEntities.MAHORAGA.get());}
    public static final String[] NAMES={"高专五条","觉醒五条","新宿五条","虎皮宿傩","新宿宿傩","原身宿傩","甚尔","暴走甚尔","魔虚罗"};
    public static List<Mob> actors(ServerPlayer p){var s=SESSIONS.get(p.getUUID());return s==null?List.of():s.actors.values().stream().map(x->x.mob).toList();}
    public static boolean start(ServerPlayer p,int red,int blue,int redCount,int blueCount,boolean terrain){
        if(!NpcControlService.editor(p)||!p.isAlive()||p.isSpectator()||red<0||red>=types().size()||blue<0||blue>=types().size()||redCount<1||redCount>6||blueCount<1||blueCount>6||SESSIONS.containsKey(p.getUUID())||p.getPersistentData().contains("uv_arena")||SESSIONS.size()>=8){send(p,"无法开始：需创造模式/管理员；每方1–6人，并先清理上一场。");return false;}
        Vec3 axis=p.getLookAngle().multiply(1,0,1).normalize();if(axis.lengthSqr()<.5)axis=new Vec3(0,0,1);Vec3 center=p.position().add(axis.scale(14)),side=axis.cross(new Vec3(0,1,0));var s=new Session(p,center,terrain);
        for(int team=1;team<=2;team++)for(int i=0;i<(team==1?redCount:blueCount);i++){
            int kind=team==1?red:blue;var actor=types().get(kind).create(p.serverLevel());if(actor==null)return false;
            Vec3 desired=center.add(side.scale(team==1?-8:8)).add(axis.scale((i-((team==1?redCount:blueCount)-1)*.5)*4));
            if(!p.serverLevel().hasChunkAt(BlockPos.containing(desired))){send(p,"附近区块未加载，请换个开阔位置。");return false;}
            var hit=p.serverLevel().clip(new ClipContext(desired.add(0,8,0),desired.add(0,-16,0),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
            if(hit.getType()==HitResult.Type.MISS){send(p,"找不到落脚地面，请在开阔地面创建对战。");return false;}
            Vec3 at=hit.getLocation().add(0,.03,0);actor.moveTo(at.x,at.y,at.z,team==1?p.getYRot()-90:p.getYRot()+90,0);
            if(!p.serverLevel().noCollision(actor,actor.getBoundingBox())){send(p,"参战位置被方块占据，请换个开阔位置。");return false;}
            actor.setPersistenceRequired();actor.getPersistentData().putInt("uv_team",team);actor.getPersistentData().putUUID("uv_arena_owner",p.getUUID());actor.getPersistentData().putBoolean("uv_generated_arena",true);
            s.actors.put(actor.getUUID(),new Score(actor,team,NAMES[kind]));
        }
        s.shinjukuMusic=(types().get(red)==DomainEntities.SHINJUKU_GOJO.get()&&types().get(blue)==DomainEntities.MEGUMI_SUKUNA.get())
                ||(types().get(blue)==DomainEntities.SHINJUKU_GOJO.get()&&types().get(red)==DomainEntities.MEGUMI_SUKUNA.get());
        SESSIONS.put(p.getUUID(),s);for(var a:s.actors.values())s.level.addFreshEntity(a.mob);
        if(s.shinjukuMusic)CombatArtsNetwork.arenaMusic(p,true);
        report(p,s);return true;
    }
    public static void clear(ServerPlayer p){if(!NpcControlService.editor(p))return;clear(p.getUUID());send(p,"本场角色已清理。地形破坏不会自动恢复。");}
    private static void clear(UUID owner){var s=SESSIONS.remove(owner);if(s==null)return;
        stopMusic(s);
        var ids=s.actors.keySet();var helpers=new ArrayList<MahoragaEntity>();for(var e:s.level.getAllEntities())if(e instanceof MahoragaEntity m&&m.ownerId().filter(ids::contains).isPresent())helpers.add(m);
        for(var helper:helpers)helper.discard();for(var a:s.actors.values()){NpcControlService.stop(a.mob);a.mob.discard();}}
    public static boolean terrainForbidden(ServerLevel level,Vec3 point){return SESSIONS.values().stream().anyMatch(s->s.level==level&&!s.terrain&&s.result.isEmpty()&&point.distanceToSqr(s.center)<64*64);}
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void protect(net.minecraftforge.event.level.BlockEvent.BreakEvent e){if(e.getLevel() instanceof ServerLevel l&&terrainForbidden(l,Vec3.atCenterOf(e.getPos())))e.setCanceled(true);}
    private static Score score(Session s,Entity entity){if(entity instanceof MahoragaEntity m&&m.owner()!=null)entity=m.owner();return entity==null?null:s.actors.get(entity.getUUID());}
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void damage(LivingDamageEvent e){
        if(e.getEntity().level().isClientSide||e.getAmount()<=0)return;for(var s:SESSIONS.values())if(s.result.isEmpty()&&s.actors.containsKey(e.getEntity().getUUID())){var a=score(s,e.getSource().getEntity());if(a!=null&&a.team!=s.actors.get(e.getEntity().getUUID()).team)a.damage+=Math.min(e.getAmount(),e.getEntity().getHealth());}}
    @SubscribeEvent public static void death(LivingDeathEvent e){for(var s:SESSIONS.values())if(s.result.isEmpty()&&s.actors.containsKey(e.getEntity().getUUID())){var a=score(s,e.getSource().getEntity());if(a!=null&&a.team!=s.actors.get(e.getEntity().getUUID()).team)a.kills++;}}
    private static int alive(Session s,int team){return (int)s.actors.values().stream().filter(a->a.team==team&&a.mob.isAlive()&&!a.mob.isRemoved()).count();}
    private static void stopMusic(Session s){
        if(!s.shinjukuMusic)return;
        s.shinjukuMusic=false;
        var player=s.level.getServer().getPlayerList().getPlayer(s.owner);
        if(player!=null)CombatArtsNetwork.arenaMusic(player,false);
    }
    private static void finish(Session s,String result){stopMusic(s);s.result=result;s.finishedAt=s.level.getGameTime();var viewer=s.level.getServer().getPlayerList().getPlayer(s.owner);if(viewer!=null)viewer.displayClientMessage(net.minecraft.network.chat.Component.literal(result+" \u00b7 \u6309 R \u67e5\u770b\u4f24\u5bb3\u7edf\u8ba1"),false);for(var a:s.actors.values()){if(a.mob instanceof JujutsuNpc n)NpcTechniqueService.clearArenaActor(n);if(a.mob.isAlive()){NpcControlService.stop(a.mob);a.mob.getPersistentData().putInt("uv_order",2);a.mob.setNoAi(true);}}
        for(var e:s.level.getAllEntities())if(e instanceof MahoragaEntity m&&m.ownerId().filter(s.actors::containsKey).isPresent()){m.setTarget(null);m.setNoAi(true);}}
    public static String result(ServerPlayer p){var s=SESSIONS.get(p.getUUID());return s==null?"暂无对战":s.result;}
    public static void status(ServerPlayer p){var s=SESSIONS.get(p.getUUID());if(s==null)send(p,"选择双方角色和人数，生成一场独立对战。");else report(p,s);}
    private static void report(ServerPlayer p,Session s){var lines=new StringBuilder(s.result.isEmpty()?"对战中":s.result);lines.append("  红 ").append(alive(s,1)).append(" / 蓝 ").append(alive(s,2)).append("  ").append(((s.finishedAt<0?s.level.getGameTime():s.finishedAt)-s.start)/20).append("秒\n");
        for(var a:s.actors.values())lines.append(a.team==1?"红 ":"蓝 ").append(a.name).append("  伤害 ").append(Math.round(a.damage)).append("  击败 ").append(a.kills).append("\n");send(p,lines.toString());}
    private static void send(ServerPlayer p,String text){CombatArtsNetwork.arenaStatus(p,text);}
    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent e){if(e.phase!=TickEvent.Phase.END)return;var server=ServerLifecycleHooks.getCurrentServer();if(server==null)return;
        for(var s:List.copyOf(SESSIONS.values())){
            var p=server.getPlayerList().getPlayer(s.owner);if(p==null||!p.isAlive()||p.serverLevel()!=s.level){clear(s.owner);continue;}
            if(s.result.isEmpty()){
                boolean unavailable=s.actors.values().stream().anyMatch(a->a.mob.isRemoved()&&a.mob.getRemovalReason()!=Entity.RemovalReason.KILLED||a.mob.level()!=s.level||a.mob.isAlive()&&a.mob.position().distanceToSqr(s.center)>128*128);
                if(unavailable)finish(s,"对战终止：角色离场或区块卸载");
                else if(alive(s,1)==0||alive(s,2)==0)finish(s,alive(s,1)==0&&alive(s,2)==0?"平局":alive(s,1)>0?"红方胜利":"蓝方胜利");
                else if(s.level.getGameTime()-s.start>=3600)finish(s,"时间到：平局");
                if(s.terrain&&s.level.getGameTime()%4==0)terrain(s,p);
            }
            if(s.level.getGameTime()%20==0)report(p,s);
        }
    }
    private static void terrain(Session s,ServerPlayer p){
        List<Vec3> centers=new ArrayList<>();for(var c:LimitlessService.snapshot(p))if(s.actors.containsKey(c.owner())&&c.phase()!=0&&c.phase()!=LastResortMotion.PHASE)centers.add(c.position());
        for(var d:DomainService.snapshot(p))if(s.actors.containsKey(d.owner())&&d.kind()==DomainKind.SHRINE&&d.age()>=DomainTimeline.formed(d.kind())&&d.closing()<0){double angle=s.level.random.nextDouble()*Math.PI*2;centers.add(d.center().add(Math.cos(angle)*16,-1,Math.sin(angle)*16));}
        int broken=0;for(var c:centers)for(var pos:BlockPos.betweenClosed(BlockPos.containing(c.add(-2,-2,-2)),BlockPos.containing(c.add(2,2,2)))){
            if(broken>=32)return;if(!s.level.hasChunkAt(pos)||Vec3.atCenterOf(pos).distanceToSqr(s.center)>48*48)continue;var state=s.level.getBlockState(pos);
            if(state.isAir()||state.hasBlockEntity()||!state.getFluidState().isEmpty()||state.getDestroySpeed(s.level,pos)<0||!p.mayBuild()||!s.level.mayInteract(p,pos))continue;
            if(net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(new net.minecraftforge.event.level.BlockEvent.BreakEvent(s.level,pos,state,p)))continue;
            if(s.level.destroyBlock(pos,false,p))broken++;
        }
    }
    @SubscribeEvent public static void logout(net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent e){clear(e.getEntity().getUUID());}
    @SubscribeEvent public static void join(net.minecraftforge.event.entity.EntityJoinLevelEvent e){if(e.getLevel().isClientSide||!e.getEntity().getPersistentData().getBoolean("uv_generated_arena"))return;var tag=e.getEntity().getPersistentData();var s=tag.hasUUID("uv_arena_owner")?SESSIONS.get(tag.getUUID("uv_arena_owner")):null;var a=s==null?null:s.actors.get(e.getEntity().getUUID());if(a==null||a.mob!=e.getEntity()||!s.result.isEmpty()){e.setCanceled(true);e.getEntity().discard();}}
    @SubscribeEvent public static void stop(net.minecraftforge.event.server.ServerStoppingEvent e){for(var id:List.copyOf(SESSIONS.keySet()))clear(id);}
}
