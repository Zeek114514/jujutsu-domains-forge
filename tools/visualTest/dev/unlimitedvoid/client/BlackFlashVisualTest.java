package dev.unlimitedvoid.client;

import com.mojang.logging.LogUtils;
import dev.unlimitedvoid.*;
import dev.unlimitedvoid.entity.JujutsuNpc;
import dev.unlimitedvoid.server.*;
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
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;
import java.util.function.Consumer;

@Mod.EventBusSubscriber(modid=UnlimitedVoid.ID,value=Dist.CLIENT)
public final class BlackFlashVisualTest {
    private static boolean started;private static int warmup,ticks,checks;private static Husk target,rctTarget,studentTarget;private static JujutsuNpc trained,control,student;private static float trainedBefore,controlBefore,studentBefore;private static boolean oldProgression;
    private static void check(boolean ok,String label){if(!ok)throw new AssertionError("BLACK_FLASH_FAIL "+label);checks++;LogUtils.getLogger().info("BLACK_FLASH_PASS {}",label);}
    private static void server(Minecraft mc,Consumer<ServerPlayer> action){mc.getSingleplayerServer().execute(()->{try{action.accept(mc.getSingleplayerServer().getPlayerList().getPlayers().get(0));}catch(Throwable error){LogUtils.getLogger().error("BLACK_FLASH_FAIL",error);mc.execute(mc::stop);}});}
    private static Husk dummy(ServerPlayer p,double x){var h=new Husk(EntityType.HUSK,p.serverLevel());h.moveTo(x,-60,2,180,0);h.setNoAi(true);h.setNoGravity(true);h.getAttribute(Attributes.MAX_HEALTH).setBaseValue(4096);h.setHealth(4096);p.serverLevel().addFreshEntity(h);return h;}
    private static JujutsuNpc npc(ServerPlayer p,EntityType<JujutsuNpc> type,double x){var n=type.create(p.serverLevel());n.moveTo(x,-60,0,0,0);n.setNoAi(false);n.getPersistentData().putInt("uv_order",2);p.serverLevel().addFreshEntity(n);return n;}
    private static void strike(LivingEntity a,Husk t){t.teleportTo(a.getX(),a.getY(),a.getZ()+2);t.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);t.invulnerableTime=0;a.swing(InteractionHand.MAIN_HAND,true);a.getPersistentData().putLong("uv_flash_demo",a.level().getGameTime()+100);t.hurt(a instanceof ServerPlayer p?p.damageSources().playerAttack(p):a.damageSources().mobAttack(a),20);}
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event){
        if(!Boolean.getBoolean("uv.blackFlashTest")||event.phase!=TickEvent.Phase.END)return;var mc=Minecraft.getInstance();GLFW.glfwHideWindow(mc.getWindow().getWindow());
        if(!started&&mc.screen instanceof TitleScreen){started=true;mc.createWorldOpenFlows().createFreshLevel("Black-Flash-QA-"+System.currentTimeMillis(),new LevelSettings("Black Flash QA",GameType.CREATIVE,false,Difficulty.NORMAL,true,new GameRules(),WorldDataConfiguration.DEFAULT),new WorldOptions(12345,false,false),a->a.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());}
        if(mc.player==null||mc.level==null||mc.screen!=null)return;if(warmup++<140){if(warmup==1)mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);return;}ticks++;
        if(ticks==10)server(mc,p->{p.serverLevel().getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,p.server);p.serverLevel().setDayTime(6000);p.teleportTo(p.serverLevel(),0,-60,0,0,0);p.setNoGravity(true);for(var m:p.serverLevel().getEntitiesOfClass(Mob.class,p.getBoundingBox().inflate(100)))m.discard();target=dummy(p,0);rctTarget=dummy(p,4);studentTarget=dummy(p,-4);trained=npc(p,DomainEntities.AWAKENED_GOJO.get(),4);control=npc(p,DomainEntities.AWAKENED_GOJO.get(),8);student=npc(p,DomainEntities.STUDENT_GOJO.get(),-4);trained.setHealth(trained.getMaxHealth()*.55f);control.setHealth(control.getMaxHealth()*.55f);student.setHealth(student.getMaxHealth()*.75f);oldProgression=DomainConfig.SURVIVAL_PROGRESSION.get();
            check(BlackFlashRules.chance(0)==2&&BlackFlashRules.chance(1)==3&&BlackFlashRules.chance(2)==4&&BlackFlashRules.chance(4)==5,"ordinary probability 2 percent, focus capped at 5 percent");});
        if(ticks==20)server(mc,p->{float before=target.getHealth();strike(p,target);check(BlackFlashRules.stage(p)==1,"first landed Black Flash enters focus one");check(before-target.getHealth()>35&&before-target.getHealth()<55,"original 2.5 times damage retained");});
        if(ticks>=19&&ticks<=52)Screenshot.grab(mc.gameDirectory,String.format(java.util.Locale.ROOT,"blackflash-%04d.png",ticks-19),mc.getMainRenderTarget(),c->{});
        if(ticks==24){check(CombatArtsClient.arcsRendered>0,"contact packet renders short branched sparks on client");Screenshot.grab(mc.gameDirectory,"blackflash-impact.png",mc.getMainRenderTarget(),c->{});}
        if(ticks==35)server(mc,p->{strike(p,target);check(BlackFlashRules.stage(p)==1,"three second cooldown rejects forced repeated hit");p.getPersistentData().remove("uv_flash_demo");});
        if(ticks==38)check(CombatArtsClient.arcsRendered==0,"contact sparks expire without lingering ribbons");
        if(ticks==40)server(mc,p->{strike(trained,rctTarget);strike(student,studentTarget);check(BlackFlashRules.stage(trained)==1&&BlackFlashRules.stage(student)==1,"trained and untrained NPCs can focus");});
        if(ticks==90)server(mc,p->{strike(p,target);check(BlackFlashRules.stage(p)==2,"second Black Flash deepens player focus");});
        if(ticks==105)server(mc,p->{trained.hurt(trained.damageSources().generic(),20);control.hurt(control.damageSources().generic(),20);trainedBefore=trained.getHealth();controlBefore=control.getHealth();studentBefore=student.getHealth();});
        if(ticks==110)server(mc,p->{strike(trained,rctTarget);strike(student,studentTarget);check(BlackFlashRules.stage(trained)==2&&trained.canReverse(),"second trained hit reconstructs existing reverse circuit");check(BlackFlashRules.stage(student)==2&&!student.canReverse(),"focus does not teach Student Gojo reverse cursed technique");});
        if(ticks==140)server(mc,p->{check(trained.getHealth()>trainedBefore&&control.getHealth()==controlBefore,"chained Black Flash shortens existing damaged RCT recovery delay");check(student.getHealth()==studentBefore,"untrained Student Gojo gains no automatic healing");});
        if(ticks==160)server(mc,p->{strike(p,target);check(BlackFlashRules.stage(p)==3,"third hit deepens focus to three");});
        if(ticks==180)server(mc,p->strike(trained,rctTarget));
        if(ticks==230)server(mc,p->{strike(p,target);check(BlackFlashRules.stage(p)==4,"fourth hit reaches bounded maximum focus");});
        if(ticks==240)Screenshot.grab(mc.gameDirectory,"blackflash-focus-four.png",mc.getMainRenderTarget(),c->{});
        if(ticks==250)server(mc,p->{strike(trained,rctTarget);check(BlackFlashRules.stage(trained)==4&&BlackFlashRules.reverseOutput(4)>BlackFlashRules.reverseOutput(2),"trained RCT output grows with consecutive focus");DomainConfig.SURVIVAL_PROGRESSION.set(true);p.setGameMode(GameType.SURVIVAL);var data=ProgressionService.data(p);data.putInt("Path",1);data.putInt("Xp",1000);data.putFloat("Energy",100);check(ProgressionService.spend(p,0)&&Math.abs(data.getFloat("Energy")-(100-ProgressionRules.cost(0)*.76f))<.01,"real technique uses discounted focus energy cost");data.putFloat("Energy",100);check(ProgressionService.spendSupport(p,20)&&Math.abs(data.getFloat("Energy")-84.8f)<.01,"support abilities also use focus efficiency");data.putFloat("Energy",50);});
        if(ticks==275)server(mc,p->{float energy=ProgressionService.data(p).getFloat("Energy");check(energy>=54&&energy<=58,"focused player regenerates cursed energy faster");p.setGameMode(GameType.CREATIVE);});
        if(ticks==300)server(mc,p->{strike(p,target);check(BlackFlashRules.stage(p)==4,"further consecutive hits refresh but never exceed stage four");});
        if(ticks==510)server(mc,p->{check(BlackFlashRules.stage(p)==0&&BlackFlashRules.stage(trained)==0,"focus expires and consecutive window resets");DomainConfig.SURVIVAL_PROGRESSION.set(true);p.setGameMode(GameType.SURVIVAL);ProgressionService.data(p).putFloat("Energy",100);check(ProgressionService.spendSupport(p,20)&&ProgressionService.data(p).getFloat("Energy")==80,"expiry removes discounted energy cost");p.setGameMode(GameType.CREATIVE);});
        if(ticks==530)server(mc,p->{strike(p,target);check(BlackFlashRules.stage(p)==1,"a new hit after timeout restarts at stage one");DomainConfig.SURVIVAL_PROGRESSION.set(oldProgression);});
        if(ticks==550){LogUtils.getLogger().info("BLACK_FLASH_TEST_COMPLETE checks={}",checks);mc.stop();}
    }
}
