package dev.unlimitedvoid.client;

import com.mojang.logging.LogUtils;
import dev.unlimitedvoid.UnlimitedVoid;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.GameType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;
import net.minecraft.core.registries.BuiltInRegistries;
import com.google.gson.*;
import java.nio.file.Files;

/** Render only a disposable copy of the city, never the user's original save. */
@Mod.EventBusSubscriber(modid=UnlimitedVoid.ID,value=Dist.CLIENT)
public final class CityVisualTest {
    private static boolean started;
    private static int ticks;
    private static volatile boolean audited;
    private static final boolean SUBWAY_MODE=System.getProperty("uv.cityView","city").equals("subway");
    private static final double[][] CITY_VIEWS={
        {90,100,100,140,32}, {.5,.1,27,180,-12}, {-60,.1,-35,0,-7},
        {-90,.6,-63,180,0}, {125,.6,0,-90,-9}, {28,.6,104,90,0},
        {23,1.01,-34,-90,0}, {17,.6,23,156,-12}, {137,1,-23,-35,-12}, {.5,.1,27,180,-12}
    };
    private static final double[][] VIEWS=SUBWAY_MODE?new double[][]{
        {134.5,1.01,3.5,0,18},{134.5,-10.99,23.5,0,-4},{114.5,-10.99,38.5,-90,0},
        {160.5,-22.99,30.5,180,-3},{154.5,-22.99,4.5,0,0},{151.5,-23.99,-100.5,0,-2},
        {166.5,-10.99,29.5,180,0}
    }:CITY_VIEWS;
    private static final String[] NAMES=SUBWAY_MODE?new String[]{"subway-entry","subway-concourse","subway-mall","subway-platform","subway-train","subway-tunnel","subway-service"}:new String[]{"overview","avenue","alley","shrine","station","river","interior","traffic-support","station-stairs","night"};
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event){
        if(!Boolean.getBoolean("uv.cityTest")||event.phase!=TickEvent.Phase.END)return;
        var mc=Minecraft.getInstance();GLFW.glfwHideWindow(mc.getWindow().getWindow());
        if(!started&&mc.screen instanceof TitleScreen){
            try {
                var blocks=new JsonObject();
                for(var block:BuiltInRegistries.BLOCK){
                    var entry=new JsonObject();var properties=new JsonObject();
                    for(var property:block.getStateDefinition().getProperties()){
                        var values=new JsonArray();for(var value:property.getPossibleValues())values.add(value.toString());
                        properties.add(property.getName(),values);
                    }
                    entry.add("properties",properties);entry.addProperty("class",block.getClass().getSimpleName());
                    blocks.add(BuiltInRegistries.BLOCK.getKey(block).toString(),entry);
                }
                Files.writeString(mc.gameDirectory.toPath().resolve("city-block-registry.json"),new GsonBuilder().setPrettyPrinting().create().toJson(blocks));
                if(Boolean.getBoolean("uv.cityRegistryOnly")){
                    started=true;LogUtils.getLogger().info("CITY_TEST_COMPLETE registryOnly=true blocks={}",blocks.size());mc.stop();return;
                }
            }catch(Exception ex){throw new RuntimeException("CITY_FAIL registry export",ex);}
            started=true;mc.createWorldOpenFlows().loadLevel(mc.screen,"City-QA");
        }
        if(mc.player==null||mc.level==null||mc.screen!=null)return;
        mc.options.hideGui=true; mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
        if(ticks>=20&&!audited)return;
        ticks++;
        if(ticks==20){
            mc.getSingleplayerServer().execute(()->{
                var p=mc.getSingleplayerServer().getPlayerList().getPlayers().get(0);
                if(!p.serverLevel().getBlockState(new BlockPos(0,-1,6)).isAir()){
                    LogUtils.getLogger().info("CITY_PASS road chunk loads");
                }else throw new AssertionError("CITY_FAIL road missing");
                try {
                    var file=mc.gameDirectory.toPath().resolve("city-audit-requests.json");
                    if(Files.exists(file)){
                        var points=JsonParser.parseString(Files.readString(file)).getAsJsonArray();var errors=new JsonArray();
                        for(var item:points){
                            var q=item.getAsJsonObject();
                            if(q.get("kind").getAsString().equals("walk")){
                                double x=q.get("x").getAsDouble(),y=q.get("y").getAsDouble(),z=q.get("z").getAsDouble();
                                var body=new net.minecraft.world.phys.AABB(x-.29,y+.001,z-.29,x+.29,y+1.799,z+.29);
                                var feet=new net.minecraft.world.phys.AABB(x-.29,y-.06,z-.29,x+.29,y+.001,z+.29);
                                boolean clear=p.serverLevel().noCollision(p,body);
                                boolean supported=p.serverLevel().getBlockCollisions(p,feet).iterator().hasNext();
                                if(!clear||!supported){var error=q.deepCopy();error.addProperty("bodyClear",clear);error.addProperty("feetSupported",supported);errors.add(error);}
                                continue;
                            }
                            var pos=new BlockPos(q.get("x").getAsInt(),q.get("y").getAsInt(),q.get("z").getAsInt());
                            var state=p.serverLevel().getBlockState(pos);
                            if(!BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString().equals(q.get("name").getAsString())||!state.canSurvive(p.serverLevel(),pos)){
                                var error=q.deepCopy();error.addProperty("actual",state.toString());errors.add(error);
                            }
                            if(q.get("kind").getAsString().equals("container")){
                                var blockEntity=p.serverLevel().getBlockEntity(pos);
                                if(!(blockEntity instanceof net.minecraft.world.Container container)||container.getContainerSize()!=27){
                                    var error=q.deepCopy();error.addProperty("containerMissing",true);errors.add(error);
                                }
                            }
                        }
                        var result=new JsonObject();result.addProperty("checked",points.size());result.add("errors",errors);
                        Files.writeString(mc.gameDirectory.toPath().resolve("city-native-audit.json"),new GsonBuilder().setPrettyPrinting().create().toJson(result));
                        if(!errors.isEmpty())throw new IllegalStateException("CITY_FAIL invalid native fixtures="+errors.size());
                        LogUtils.getLogger().info("CITY_NATIVE_AUDIT_PASS checked={}",points.size());
                    }
                    audited=true;
                }catch(Exception ex){LogUtils.getLogger().error("CITY_FAIL native fixture audit",ex);mc.execute(mc::stop);}
            });
        }
        if(ticks==180&&SUBWAY_MODE){
            mc.getSingleplayerServer().execute(()->{
                try{
                    var points=JsonParser.parseString(Files.readString(mc.gameDirectory.toPath().resolve("city-audit-requests.json"))).getAsJsonArray();
                    var errors=new JsonArray();int checked=0,min=15;
                    for(var item:points){
                        var q=item.getAsJsonObject();
                        if(!q.get("kind").getAsString().equals("walk")||!q.get("stage").getAsString().startsWith("subway-")||q.get("y").getAsDouble()>=0)continue;
                        var pos=BlockPos.containing(q.get("x").getAsDouble(),q.get("y").getAsDouble()+.5,q.get("z").getAsDouble());
                        int level=mc.getSingleplayerServer().overworld().getBrightness(net.minecraft.world.level.LightLayer.BLOCK,pos);checked++;min=Math.min(min,level);
                        if(level<5){var error=q.deepCopy();error.addProperty("blockLight",level);errors.add(error);}
                    }
                    var result=new JsonObject();result.addProperty("checked",checked);result.addProperty("minimum",min);result.add("errors",errors);
                    Files.writeString(mc.gameDirectory.toPath().resolve("subway-light-audit.json"),new GsonBuilder().setPrettyPrinting().create().toJson(result));
                    if(!errors.isEmpty())throw new IllegalStateException("CITY_FAIL underground light points="+errors.size());
                    LogUtils.getLogger().info("SUBWAY_LIGHT_PASS checked={} minimum={}",checked,min);
                }catch(Exception ex){LogUtils.getLogger().error("CITY_FAIL subway lighting",ex);mc.execute(mc::stop);}
            });
        }
        for(int i=0;i<VIEWS.length;i++){
            int start=80+i*160;
            if(ticks==start){
                var v=VIEWS[i];mc.getSingleplayerServer().execute(()->{
                    var p=mc.getSingleplayerServer().getPlayerList().getPlayers().get(0);
                    p.setGameMode(GameType.SPECTATOR);p.teleportTo(p.serverLevel(),v[0],v[1],v[2],(float)v[3],(float)v[4]);
                    p.serverLevel().setDayTime(!SUBWAY_MODE&&v==VIEWS[VIEWS.length-1]?18000:6000);
                });
            }
            if(ticks==start+140){
                Screenshot.grab(mc.gameDirectory,"city-"+NAMES[i]+".png",mc.getMainRenderTarget(),c->{});
                LogUtils.getLogger().info("CITY_CAPTURE {}",NAMES[i]);
            }
        }
        if(ticks==120+VIEWS.length*160){LogUtils.getLogger().info("CITY_TEST_COMPLETE captures={}",VIEWS.length);mc.stop();}
    }
}
