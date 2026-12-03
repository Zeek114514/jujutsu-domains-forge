package dev.unlimitedvoid.client;

import dev.unlimitedvoid.*;
import dev.unlimitedvoid.entity.JujutsuNpc;
import dev.unlimitedvoid.server.*;
import com.mojang.logging.LogUtils;

import net.minecraft.client.*;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.level.*;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;
import java.util.function.Consumer;

@Mod.EventBusSubscriber(modid=UnlimitedVoid.ID,value=Dist.CLIENT)
public final class BindingVowVisualTest {
    private static boolean started;private static int warmup,ticks,checks;private static Husk victim;private static JujutsuNpc gojo,sukuna;private static float maximumHit;private static java.util.UUID attacker;
    private static void check(boolean value,String name){if(!value)throw new AssertionError("VOW_FAIL "+name);checks++;LogUtils.getLogger().info("VOW_PASS {}",name);}
    private static void server(Minecraft mc,Consumer<ServerPlayer> task){mc.getSingleplayerServer().execute(()->{try{task.accept(mc.getSingleplayerServer().getPlayerList().getPlayers().get(0));}catch(Throwable e){LogUtils.getLogger().error("VOW_FAIL",e);mc.execute(mc::stop);}});}
    private static void reset(LivingEntity e){BindingVowService.cancel(e);e.getPersistentData().remove("uv_vow_ready");e.getPersistentData().remove("uv_vow_burn");}
    private static void key(int code){KeyMapping.click(com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM.getOrCreate(code));}
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void hit(LivingHurtEvent e){if(!e.getEntity().level().isClientSide&&e.getEntity()==victim&&e.getSource().getEntity()!=null&&e.getSource().getEntity().getUUID().equals(attacker))maximumHit=Math.max(maximumHit,e.getAmount());}
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event){
        if(!Boolean.getBoolean("uv.vowTest")||event.phase!=TickEvent.Phase.END)return;var mc=Minecraft.getInstance();
        if(!started&&mc.screen instanceof TitleScreen){started=true;mc.createWorldOpenFlows().createFreshLevel("vows-qa-"+System.currentTimeMillis(),new LevelSettings("Binding Vows QA",GameType.CREATIVE,false,Difficulty.NORMAL,true,new GameRules(),WorldDataConfiguration.DEFAULT),new WorldOptions(12345,false,false),a->a.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());}
        if(mc.player==null||mc.level==null)return;if(warmup<160){if(mc.screen==null)warmup++;return;}ticks++;
        if(ticks==5)server(mc,p->{p.serverLevel().getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,p.server);p.teleportTo(p.serverLevel(),0,-60,0,0,0);p.setNoGravity(true);p.serverLevel().setDayTime(6000);victim=new Husk(EntityType.HUSK,p.serverLevel());victim.moveTo(0,-60,8,180,0);victim.setNoAi(true);victim.setNoGravity(true);victim.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024);victim.setHealth(1024);p.serverLevel().addFreshEntity(victim);attacker=p.getUUID();});
        if(ticks==10)key(GLFW.GLFW_KEY_N);
        if(ticks==18){check(mc.screen instanceof BindingVowScreen,"N opens binding menu");Screenshot.grab(mc.gameDirectory,"vow-menu.png",mc.getMainRenderTarget(),c->{});int y=Math.max(28,mc.screen.height/2-90);mc.screen.mouseClicked(mc.screen.width/2-140,y+9,0);}
        if(ticks==25)server(mc,p->{check(BindingVowService.preparing(p),"real menu packet starts preparation");LimitlessService.request(p,LimitlessKind.RED);check(!LimitlessService.hasActive(p.getUUID()),"preparation blocks premature casting");check(!BindingVowService.arm(p,3),"contracts cannot stack");});
        if(ticks==65)server(mc,p->{check(!BindingVowService.preparing(p)&&BindingVowService.kind(p)==1,"public windup completes");maximumHit=0;LimitlessService.request(p,LimitlessKind.RED);check(BindingVowService.kind(p)==0&&LimitlessService.hasActive(p.getUUID()),"accepted technique consumes public vow once");});
        if(ticks==145)server(mc,p->{check(maximumHit>LimitlessKind.RED.damage*1.2&&maximumHit<=LimitlessKind.RED.damage*1.301,"public Red deals amplified real damage");reset(p);LimitlessService.nullify(p.getUUID());LimitlessService.reset(p);check(BindingVowService.arm(p,1),"second preparation starts");p.teleportTo(2,-60,0);});
        if(ticks==150)server(mc,p->{check(BindingVowService.kind(p)==0,"moving away interrupts preparation");check(!BindingVowService.arm(p,1),"interrupted preparation retains cooldown");reset(p);p.teleportTo(0,-60,0);check(BindingVowService.arm(p,1),"hit interruption setup");p.setGameMode(GameType.SURVIVAL);p.invulnerableTime=0;p.hurt(p.damageSources().magic(),1);check(BindingVowService.kind(p)==0,"real damage interrupts preparation");p.setGameMode(GameType.CREATIVE);reset(p);});
        if(ticks==160)server(mc,p->{ProgressionService.data(p).putFloat("Energy",100);check(BindingVowService.arm(p,3),"all-in arms in creative with real resource pool");maximumHit=0;LimitlessService.request(p,LimitlessKind.RED);check(ProgressionService.data(p).getFloat("Energy")==0,"all-in consumes all energy");check(BindingVowService.burnout(p)>580,"all-in starts independent burnout");check(!CombatArtsService.amplify(p)&&!CombatArtsService.simple(p),"burnout blocks support techniques");LimitlessService.request(p,LimitlessKind.BLUE);check(LimitlessService.snapshot(p).stream().noneMatch(c->c.owner().equals(p.getUUID())&&c.kind()==LimitlessKind.BLUE),"burnout blocks another technique");DomainService.toggle(p);check(!DomainService.ownsDomain(p),"burnout blocks domain");DomainService.resetBurnout(p);check(BindingVowService.burnout(p)>0,"ordinary reset key cannot bypass binding penalty");});
        if(ticks==240)server(mc,p->{check(maximumHit>LimitlessKind.RED.damage*1.5,"reserved all-in Red still lands during burnout");check(ProgressionService.data(p).getFloat("Energy")==0,"energy does not regenerate during burnout");reset(p);LimitlessService.nullify(p.getUUID());check(BindingVowService.arm(p,2),"compact domain arms");DomainService.toggle(p);check(DomainService.ownsDomain(p)&&BindingVowService.kind(p)==0,"domain accepts and consumes compact vow");});
        if(ticks==510)server(mc,p->{var d=DomainService.snapshot(p).stream().filter(s->s.owner().equals(p.getUUID())).findFirst().orElseThrow();check(Math.abs(d.radius()-16*.6)<.01,"compact Void real radius is 9.6");victim.teleportTo(8,-60,0);ClosedBarrier.tick();check(ClosedBarrier.blocksTeleport(victim,new net.minecraft.world.phys.Vec3(12,-60,0)),"physical barrier enforces smaller radius");for(int i=0;i<8;i++)DomainService.strikeBarrier(p.serverLevel(),p.getUUID(),new net.minecraft.world.phys.Vec3(20,-59,0),24,100);check(DomainService.barrierIntegrity(p.getUUID())>.32f,"compact barrier survives eight normal shell hits");DomainService.nullify(p.getUUID());DomainService.resetBurnout(p);reset(p);});
        if(ticks==565)server(mc,p->{DomainService.cycle(p);check(BindingVowService.arm(p,2),"compact Shrine arms");DomainService.toggle(p);});
        if(ticks==740)server(mc,p->{var d=DomainService.snapshot(p).stream().filter(s->s.owner().equals(p.getUUID())).findFirst().orElseThrow();check(d.kind()==DomainKind.SHRINE&&Math.abs(d.radius()-DomainConfig.SHRINE_RADIUS.get()*.6)<.1,"compact Shrine radius matches config times .6");DomainService.nullify(p.getUUID());
            gojo=DomainEntities.AWAKENED_GOJO.get().create(p.serverLevel());gojo.moveTo(15,-60,0,0,0);gojo.setNoAi(true);gojo.setNoGravity(true);p.serverLevel().addFreshEntity(gojo);victim.teleportTo(15,-60,8);victim.setHealth(1024);attacker=gojo.getUUID();maximumHit=0;
            check(BindingVowService.arm(gojo,3),"NPC can arm same all-in vow");check(NpcTechniqueService.start(gojo,LimitlessKind.RED,victim,false),"NPC accepts empowered Red");check(BindingVowService.energy(gojo)==0&&BindingVowService.burnout(gojo)>0,"NPC pays energy and burnout");check(!NpcTechniqueService.start(gojo,LimitlessKind.BLUE,victim,false)&&!DomainService.expandNpc(gojo,true),"NPC cannot bypass burnout");});
        if(ticks==830)server(mc,p->{check(maximumHit>72*gojo.attackScale()*1.5,"NPC empowered Red lands with captured multiplier");
            sukuna=DomainEntities.SUKUNA_16.get().create(p.serverLevel());sukuna.moveTo(15,-60,6,180,0);sukuna.setNoAi(true);sukuna.setNoGravity(true);p.serverLevel().addFreshEntity(sukuna);sukuna.setNoAi(false);reset(sukuna);victim.teleportTo(15,-60,3);attacker=sukuna.getUUID();maximumHit=0;
            check(BindingVowService.arm(sukuna,3)&&SukunaCombatService.startSlash(sukuna,victim),"Sukuna reserves all-in slash");});
        if(ticks==860)server(mc,p->{check(maximumHit>44*sukuna.attackScale()*1.5,"all-in slash impact is not suppressed by its own burnout");reset(p);ProgressionService.data(p).putFloat("Energy",10);check(!BindingVowService.arm(p,3),"insufficient energy cannot arm all-in");ProgressionService.data(p).putFloat("Energy",100);check(BindingVowService.arm(p,1),"expiry test arms");});
        if(ticks==1105)server(mc,p->{check(BindingVowService.kind(p)==0,"unused contract expires without banking bonus");reset(p);check(BindingVowService.arm(p,2),"cancellation test arms");BindingVowService.cancel(p);check(BindingVowService.kind(p)==0&&!BindingVowService.arm(p,2),"cancel never refunds cooldown");});
        if(ticks==1120){LogUtils.getLogger().info("VOW_TEST_COMPLETE checks={}",checks);mc.stop();}
    }
}
