package dev.unlimitedvoid.client;

import dev.unlimitedvoid.*;
import dev.unlimitedvoid.entity.*;
import dev.unlimitedvoid.server.*;
import dev.unlimitedvoid.network.*;
import com.mojang.logging.LogUtils;
import net.minecraft.client.*;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.*;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.sound.PlaySoundSourceEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;
import java.util.function.Consumer;

@Mod.EventBusSubscriber(modid=UnlimitedVoid.ID,value=Dist.CLIENT)
public final class TechniqueLoadoutVisualTest {
    private static boolean started;private static int warmup,ticks,checks;private static Husk victim;private static MahoragaEntity pet;private static float health;
    private static final java.util.concurrent.atomic.AtomicInteger gojoVoices = new java.util.concurrent.atomic.AtomicInteger();
    private static final java.util.concurrent.atomic.AtomicInteger playerSummonVoices = new java.util.concurrent.atomic.AtomicInteger();
    private static final java.util.concurrent.atomic.AtomicInteger npcSummonVoices = new java.util.concurrent.atomic.AtomicInteger();
    private static JujutsuNpc summonCaster;
    private static MahoragaEntity npcSummon;
    @SubscribeEvent public static void formVoice(PlaySoundSourceEvent event) {
        if (!Boolean.getBoolean("uv.loadoutTest")) return;
        switch (event.getSound().getLocation().toString()) {
            case "unlimitedvoid:gojo_transform_voice" -> gojoVoices.incrementAndGet();
            case "unlimitedvoid:mahoraga_player_summon" -> playerSummonVoices.incrementAndGet();
            case "unlimitedvoid:mahoraga_npc_summon" -> npcSummonVoices.incrementAndGet();
        }
    }
    private static void check(boolean value,String text){if(!value)throw new AssertionError("LOADOUT_FAIL "+text);checks++;LogUtils.getLogger().info("LOADOUT_PASS {}",text);}
    private static void server(Minecraft mc,Consumer<ServerPlayer> task){mc.getSingleplayerServer().execute(()->{try{task.accept(mc.getSingleplayerServer().getPlayerList().getPlayers().get(0));}catch(Throwable e){LogUtils.getLogger().error("LOADOUT_FAIL",e);mc.execute(mc::stop);}});}
    private static void key(int code,boolean down){var k=com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM.getOrCreate(code);KeyMapping.set(k,down);if(down)KeyMapping.click(k);}
    private static void tap(int code){key(code,true);key(code,false);}
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event){
        if(!Boolean.getBoolean("uv.loadoutTest")||event.phase!=TickEvent.Phase.END)return;var mc=Minecraft.getInstance();
        if (Boolean.getBoolean("uv.fugaNetwork") || Boolean.getBoolean("uv.fugaObserver")) {
            LoadoutNetworkVisualTest.tick(mc);
            return;
        }
        if(!started&&mc.screen instanceof TitleScreen){started=true;mc.createWorldOpenFlows().createFreshLevel("loadout-qa-"+System.currentTimeMillis(),new LevelSettings("Technique Loadout QA",GameType.CREATIVE,false,Difficulty.NORMAL,true,new GameRules(),WorldDataConfiguration.DEFAULT),new WorldOptions(12345,false,false),a->a.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());}
        if(mc.player==null||mc.level==null)return;if(warmup<160){if(mc.screen==null)warmup++;return;}ticks++;
        if(ticks==1){
            check(TechniqueLoadoutClient.self(),"new players start in their own form");
            server(mc,p->{
                checkBlindfoldRecipe(p);
                check(TechniqueLoadoutService.form(p)==TechniqueForm.SELF&&!TechniqueLoadoutService.passives(p)&&!PlayerSlashService.request(p,false)&&!PlayerSummonService.summon(p),"self has no borrowed passives, slash or summon");
                TechniqueLoadoutService.domain(p);
                check(!DomainService.ownsDomain(p),"self cannot open a borrowed domain");
            });
            tap(GLFW.GLFW_KEY_J);
        }
        if(ticks==3)choose(mc,GLFW.GLFW_KEY_1);
        if(ticks==5)server(mc,p->{
            p.serverLevel().getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,p.server);p.serverLevel().getGameRules().getRule(GameRules.RULE_NATURAL_REGENERATION).set(false,p.server);p.teleportTo(p.serverLevel(),0,-60,0,0,0);p.setNoGravity(true);p.serverLevel().setDayTime(6000);
            p.setGameMode(GameType.SURVIVAL);var d=ProgressionService.data(p);d.putInt("Path",1);d.putInt("Xp",760);d.putFloat("Energy",100);
            victim=new Husk(EntityType.HUSK,p.serverLevel());victim.moveTo(0,-60,8,180,0);victim.setNoAi(true);victim.setNoGravity(true);victim.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024);victim.setHealth(1024);p.serverLevel().addFreshEntity(victim);
            check(TechniqueLoadoutService.gojo(p)&&PlayerTechniquePassives.infinity(p),"Gojo loadout grants Infinity automatically");float hp=p.getHealth();p.invulnerableTime=0;check(!p.hurt(p.damageSources().mobAttack(victim),4)&&p.getHealth()==hp,"automatic Infinity blocks actual melee");
            check(ProgressionService.spendSupport(p,20)&&Math.abs(d.getFloat("Energy")-90)<.01,"Six Eyes halves actual support cost");p.invulnerableTime=0;check(p.hurt(ShrineRules.source(victim,true),2),"true slash source bypasses Infinity");p.setHealth(p.getMaxHealth());
            TechniqueLoadoutService.sync(p);
        });
        if(ticks==6)LogUtils.getLogger().info("LOADOUT_EARLY_KEYS {}",java.util.Arrays.stream(mc.options.keyMappings).map(KeyMapping::getName).toList());
        if(ticks==10)key(GLFW.GLFW_KEY_Z,true);
        if(ticks==12)tap(GLFW.GLFW_KEY_J);
        if(ticks==18)server(mc,p->{check(TechniqueLoadoutService.gojo(p)&&LimitlessService.hasActive(p.getUUID()),"switch is rejected during actual held Blue");});
        if(ticks==20)key(GLFW.GLFW_KEY_Z,false);
        if(ticks==70)server(mc,p->{check(LimitlessService.snapshot(p).stream().anyMatch(s->s.owner().equals(p.getUUID())&&s.kind()==LimitlessKind.BLUE),"short Z retains ordinary Blue behavior");LimitlessService.nullify(p.getUUID());LimitlessService.reset(p);LimitlessService.request(p,LimitlessKind.PURPLE);check(LimitlessService.cooldown(p,LimitlessKind.PURPLE)>0,"Purple cooldown reserved before switch");LimitlessService.nullify(p.getUUID());});
        if(ticks==84)server(mc,p->check(!TechniqueLoadoutService.change(p,TechniqueForm.SUKUNA)&&TechniqueLoadoutService.gojo(p),"server rejects direct Gojo to Sukuna"));
        if(ticks==85)tap(GLFW.GLFW_KEY_J);
        if(ticks==91){check(TechniqueLoadoutClient.self(),"J returns Gojo to self");tap(GLFW.GLFW_KEY_J);}
        if(ticks==93)choose(mc,GLFW.GLFW_KEY_2);
        if(ticks==97)server(mc,p->{check(TechniqueLoadoutService.sukuna(p)&&DomainService.selection(p)==DomainKind.SHRINE,"selecting Sukuna through self assigns Shrine");check(!PlayerTechniquePassives.infinity(p),"old Infinity turns off immediately");p.invulnerableTime=0;float hp=p.getHealth();check(p.hurt(p.damageSources().mobAttack(victim),2)&&p.getHealth()<hp,"Sukuna is physically vulnerable after switch");p.teleportTo(p.serverLevel(),0,-60,0,0,0);p.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);ProgressionService.data(p).putInt("SukunaFingers",20);ProgressionService.data(p).putFloat("Energy",150);victim.teleportTo(0,-60,8);victim.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);health=victim.getHealth();});
        if(ticks==100)tap(GLFW.GLFW_KEY_Z);
        if(ticks==105)server(mc,p->{check(PlayerSlashService.casting(p)||PlayerSlashService.cooldown(p,false)>0,"Z packet reaches the Sukuna slash service");});
        if(ticks==115)server(mc,p->{check(victim.getHealth()<health,"same Z key deals actual Dismantle damage");check(PlayerSlashService.cooldown(p,false)>0,"Dismantle has server cooldown");victim.teleportTo(0,-60,2.5);victim.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);health=victim.getHealth();});
        if(ticks==120)tap(GLFW.GLFW_KEY_X);
        if(ticks==135)server(mc,p->{check(victim.getHealth()<health-25,"same X key lands close-range Cleave");});
        if(ticks==140)tap(GLFW.GLFW_KEY_C);
        if(ticks==145)tap(GLFW.GLFW_KEY_J);
        if(ticks==155)server(mc,p->{check(FugaService.casting(p.getUUID())&&TechniqueLoadoutService.sukuna(p),"C casts Furnace and prevents switching mid-cast");FugaService.cancel(p.getUUID());p.setGameMode(GameType.CREATIVE);});
        if(ticks==165)mc.options.keyShift.setDown(true);
        if(ticks==168)tap(GLFW.GLFW_KEY_C);
        if(ticks==173)mc.options.keyShift.setDown(false);
        if(ticks==180)server(mc,p->{
            check(p.getPersistentData().hasUUID("uv_player_mahoraga"),"Shift+C creates a real player summon");pet=(MahoragaEntity)p.serverLevel().getEntity(p.getPersistentData().getUUID("uv_player_mahoraga"));check(pet!=null&&pet.owner()==p&&!pet.enemy(p),"Mahoraga binds to player and cannot target owner");check(!PlayerSummonService.summon(p)&&PlayerSummonService.cooldown(p)>0,"duplicate summon and cooldown bypass rejected");check(pet.emerging(),"player summon uses existing emergence animation");
            p.getPersistentData().putLong("uv_vow_burn",p.level().getGameTime()+100);p.setHealth(10);health=p.getHealth();check(!PlayerSlashService.request(p,false)&&!PlayerSummonService.summon(p),"binding burnout blocks slash and summon");
        });
        if(ticks==200)server(mc,p->check(!TechniqueLoadoutService.change(p,TechniqueForm.GOJO)&&TechniqueLoadoutService.sukuna(p),"server rejects direct Sukuna to Gojo"));
        if(ticks==202)check(playerSummonVoices.get()==1&&npcSummonVoices.get()==0,"one player summon voice despite duplicate and burnout requests");
        if(ticks==205)tap(GLFW.GLFW_KEY_J);
        if(ticks==212){check(TechniqueLoadoutClient.self(),"J returns Sukuna to self");tap(GLFW.GLFW_KEY_J);}
        if(ticks==214)choose(mc,GLFW.GLFW_KEY_1);
        if(ticks==220)server(mc,p->{check(TechniqueLoadoutService.gojo(p)&&!PlayerTechniquePassives.infinity(p),"switch cannot evade existing burnout");check(pet.dismissing()||pet.isRemoved(),"switching away dismisses owned Mahoraga");check(LimitlessService.cooldown(p,LimitlessKind.PURPLE)>0,"switching away and back preserves Purple cooldown");check(p.getHealth()==health,"burnout pauses automatic reverse healing");p.getPersistentData().putLong("uv_vow_burn",p.level().getGameTime()+5);p.setGameMode(GameType.SURVIVAL);ProgressionService.data(p).putInt("Path",1);ProgressionService.data(p).putFloat("Energy",100);});
        if(ticks==250)server(mc,p->{check(PlayerTechniquePassives.infinity(p),"Infinity resumes after burnout");check(p.getHealth()>health,"reverse technique heals after recovery delay");
            var a=new net.minecraftforge.event.entity.living.LivingHurtEvent(victim,p.damageSources().playerAttack(p),10);PlayerTechniquePassives.damage(a);check(a.getAmount()==10,"Gojo does not retain Sukuna melee bonus");p.setGameMode(GameType.CREATIVE);victim.teleportTo(16,-60,8);victim.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);TechniqueLoadoutService.sync(p);
        });
        if(ticks==258)mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        if(ticks==260)Screenshot.grab(mc.gameDirectory,"loadout-gojo.png",mc.getMainRenderTarget(),c->{});
        if(ticks==270)tap(GLFW.GLFW_KEY_J);
        if(ticks==276)tap(GLFW.GLFW_KEY_J);
        if(ticks==278)choose(mc,GLFW.GLFW_KEY_2);
        if(ticks==292){check(TechniqueLoadoutClient.sukuna(),"client HUD follows authoritative family");Screenshot.grab(mc.gameDirectory,"loadout-sukuna.png",mc.getMainRenderTarget(),c->{});check(SukunaMarkings.faceQuads>0,"Sukuna face markings render on original player skin");server(mc,p->{
            var h=new net.minecraftforge.event.entity.living.LivingHurtEvent(victim,p.damageSources().playerAttack(p),10);PlayerTechniquePassives.damage(h);check(Math.abs(h.getAmount()-12)<.01,"Sukuna physical strengthening increases melee by 20 percent");
            p.setGameMode(GameType.SURVIVAL);ProgressionService.data(p).putInt("SukunaFingers",0);check(!TechniqueLoadoutService.passives(p)&&!PlayerSlashService.request(p,false)&&!PlayerSummonService.summon(p),"Sukuna skills stay locked at zero fingers even with high XP");ProgressionService.data(p).remove("SukunaFingers");ProgressionService.data(p).putInt("Path",2);check(ProgressionService.fingers(p)==1,"legacy Sukuna saves recover the original finger");check(!ProgressionService.unlocked(p,SukunaProgression.CLEAVE),"Cleave awaits the fourth finger");p.setGameMode(GameType.CREATIVE);
            summonCaster=DomainEntities.MEGUMI_SUKUNA.get().create(p.serverLevel());
            summonCaster.moveTo(9,-60,0,0,0);
            p.serverLevel().addFreshEntity(summonCaster);
            check(SukunaCombatService.summon(summonCaster,victim),"Sukuna NPC performs the normal summon");
            npcSummon=(MahoragaEntity)p.serverLevel().getEntity(summonCaster.getPersistentData().getUUID("uv_mahoraga_uuid"));
            check(npcSummon!=null&&npcSummon.owner()==summonCaster,"NPC summon has the correct owner");
            check(!SukunaCombatService.summon(summonCaster,victim),"NPC duplicate summon rejected");
            summonCaster.setNoAi(true);
        });}
        if(ticks==294)mc.options.setCameraType(CameraType.FIRST_PERSON);
        if(ticks==298){check(SukunaMarkings.firstPersonQuads>0,"first-person block arm renders curse markings");Screenshot.grab(mc.gameDirectory,"loadout-sukuna-hand.png",mc.getMainRenderTarget(),c->{});}
        if(ticks==310){
            check(npcSummonVoices.get()==1&&playerSummonVoices.get()==1,"NPC uses its own voice exactly once");
            server(mc,p->{summonCaster.discard();npcSummon.discard();});
        }
        if(ticks==315)server(mc,p->{TechniqueLoadoutService.domain(p);check(DomainService.selection(p)==DomainKind.SHRINE&&DomainService.ownsDomain(p),"shared domain action selects Shrine for Sukuna");check(!TechniqueLoadoutService.change(p,TechniqueForm.SELF),"active domain prevents loadout switch");DomainService.nullify(p.getUUID());});
        if(ticks==370)server(mc,p->{check(TechniqueLoadoutService.change(p,TechniqueForm.SELF)&&TechniqueLoadoutService.change(p,TechniqueForm.GOJO),"switch available after domain teardown");TechniqueLoadoutService.domain(p);check(DomainService.selection(p)==DomainKind.VOID&&!DomainService.ownsDomain(p)&&DomainService.cooldown(p)>0,"domain cooldown persists across loadout switch");DomainService.resetBurnout(p);});
        if(ticks==375)server(mc,p->TechniqueLoadoutService.domain(p));
        if(ticks==380)server(mc,p->{check(DomainService.ownsDomain(p),"shared domain action opens Void after legitimate cooldown reset");DomainService.nullify(p.getUUID());});
        if(ticks==385)server(mc,TechniqueLoadoutVisualTest::checkSukunaFingerLoot);
        if(ticks==370){LogUtils.getLogger().info("LOADOUT_REGISTERED_KEYS {}",java.util.Arrays.stream(mc.options.keyMappings).map(KeyMapping::getName).toList());long slots=java.util.Arrays.stream(mc.options.keyMappings).filter(k->k.getName().equals("key.unlimitedvoid.blue")||k.getName().equals("key.unlimitedvoid.red")||k.getName().equals("key.unlimitedvoid.purple")).count();check(slots==3,"only three shared attack bindings registered");check(java.util.Arrays.stream(mc.options.keyMappings).filter(k->k.getName().equals("key.unlimitedvoid.expand")).count()==1,"domain key is registered exactly once");check(java.util.Arrays.stream(mc.options.keyMappings).noneMatch(k->k.getName().equals("key.unlimitedvoid.cycle")||k.getName().equals("key.unlimitedvoid.fuga")||k.getName().equals("key.unlimitedvoid.fuga_reset")),"redundant domain cycle and fire keys removed");}
        if (ticks >= 440) testFormLifecycle(mc);
    }

    private static void checkBlindfoldRecipe(ServerPlayer player) {
        var level = player.serverLevel();
        var table = new CraftingMenu(99, player.getInventory(), ContainerLevelAccess.create(level, player.blockPosition()));
        var materials = new net.minecraft.world.item.Item[]{
                Items.ENDER_EYE, Items.ENDER_EYE, Items.ENDER_EYE,
                Items.BLACK_WOOL, Items.NETHER_STAR, Items.BLACK_WOOL,
                Items.ENDER_EYE, Items.ENDER_EYE, Items.ENDER_EYE
        };
        for (int i = 0; i < materials.length; i++) table.getSlot(i + 1).set(new ItemStack(materials[i]));
        var result = table.getSlot(0).getItem();
        check(result.is(DomainItems.BLINDFOLD.get()) && result.getCount() == 1, "crafting table produces one blindfold");
        table.getSlot(5).set(ItemStack.EMPTY);
        check(table.getSlot(0).getItem().isEmpty(), "blindfold requires the center nether star");
        for (int i = 1; i <= 9; i++) table.getSlot(i).set(ItemStack.EMPTY);
        for (int i = 1; i <= 3; i++) table.getSlot(i).set(new ItemStack(Items.BLACK_WOOL));
        table.getSlot(4).set(new ItemStack(Items.STRING));
        table.getSlot(6).set(new ItemStack(Items.STRING));
        check(table.getSlot(0).getItem().isEmpty(), "old wool and string recipe no longer works");
    }

    private static void checkSukunaFingerLoot(ServerPlayer player) {
        var params = new LootParams.Builder(player.serverLevel())
                .withParameter(LootContextParams.ORIGIN, player.position())
                .create(LootContextParamSets.CHEST);
        var testTables = java.util.List.of(BuiltInLootTables.ANCIENT_CITY, BuiltInLootTables.ANCIENT_CITY_ICE_BOX,
                BuiltInLootTables.NETHER_BRIDGE, BuiltInLootTables.ABANDONED_MINESHAFT, BuiltInLootTables.BURIED_TREASURE,
                BuiltInLootTables.SIMPLE_DUNGEON);
        var tables = player.server.getLootData();
        int sampleSize = 2048;
        for (var id : testTables) {
            var table = tables.getLootTable(id);
            var seeds = new java.util.Random(20261124L);
            int hits = 0;
            int maxPerChest = 0;
            for (int i = 0; i < sampleSize; i++) {
                int count = table.getRandomItems(params, seeds.nextLong()).stream()
                        .filter(stack -> stack.is(DomainItems.SUKUNA_FINGER.get()))
                        .mapToInt(ItemStack::getCount).sum();
                if (count > 0) hits++;
                maxPerChest = Math.max(maxPerChest, count);
            }
            boolean eligible = !id.equals(BuiltInLootTables.SIMPLE_DUNGEON);
            check(eligible ? hits > 0 && hits < 30 && maxPerChest == 1 : hits == 0,
                    id + " yielded " + hits + " fingers in " + sampleSize + " chest rolls");
        }
    }

    static void choose(Minecraft mc, int key) {
        if (!(mc.screen instanceof TechniqueLoadoutClient.FormScreen screen))
            throw new AssertionError("LOADOUT_FAIL form selection screen did not open");
        screen.keyPressed(key, 0, 0);
    }

    private static int lifecycleStep;
    private static JujutsuNpc slashGojo, slashMiss;
    private static Husk slashCovered, slashLoanTarget;
    private static ServerPlayer slashTestPlayer;
    private static float slashInitialEnergy;
    private static int slashTestAt;
    private static final String SLASH_READY = "uv_world_slash_ready";
    private static void testFormLifecycle(Minecraft mc) {
        if (ticks > 1800) throw new AssertionError("LOADOUT_FAIL form lifecycle timeout at step " + lifecycleStep);
        boolean fullyMarked = TechniqueLoadoutClient.sukuna() && SukunaMarkings.weight(mc.player.getUUID(), 12, 0) > .99f;
        switch (lifecycleStep) {
            case 0 -> {
                check(TechniqueLoadoutClient.gojo() && SukunaMarkings.weight(mc.player.getUUID(), 0, 0) < .01f,
                    "prior Gojo transition completed before first survival route test");
                check(gojoVoices.get()==3,"three successful Gojo selections play exactly one voice each");
                lifecycleStep++;
                server(mc, p -> {
                    p.serverLevel().getGameRules().getRule(GameRules.RULE_DO_IMMEDIATE_RESPAWN).set(true, p.server);
                    p.setRespawnPosition(Level.OVERWORLD, new net.minecraft.core.BlockPos(0,-60,0), 0, true, false);
                    p.setGameMode(GameType.SURVIVAL);
                    ProgressionService.data(p).putInt("Path", 1);
                    ProgressionService.data(p).putInt("SukunaFingers", 0);
                    check(TechniqueLoadoutService.change(p,TechniqueForm.SELF),"leave Gojo after teardown");
                    p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(DomainItems.SUKUNA_FINGER.get()));
                    ProgressionService.sync(p,false);
                });
            }
            case 1 -> {
                if (!TechniqueLoadoutClient.self() || !mc.player.getMainHandItem().is(DomainItems.SUKUNA_FINGER.get())) return;
                mc.options.keyUse.setDown(true);
                KeyMapping.click(mc.options.keyUse.getKey());
                lifecycleStep++;
            }
            case 2 -> {
                if (ProgressionClient.fingers() != 1 || !mc.player.getMainHandItem().isEmpty()) return;
                mc.options.keyUse.setDown(false);
                lifecycleStep++;
                server(mc, p -> {
                    check(ProgressionService.fingers(p)==1 && p.getMainHandItem().isEmpty(),
                            "holding use finishes eating and consumes one finger in survival");
                    check(ProgressionService.data(p).getInt("Path")==1 && TechniqueLoadoutService.form(p)==TechniqueForm.SELF,
                            "eating a finger preserves Gojo awakening and current form");
                    check(ProgressionService.unlocked(p,SukunaProgression.DISMANTLE)
                            && !ProgressionService.unlocked(p,SukunaProgression.CLEAVE),
                            "the first finger unlocks Dismantle but not Cleave");
                    check(!ProgressionService.spend(p,3) && !ProgressionService.spend(p,5),
                            "high mastery cannot bypass the Furnace or Shrine finger gates");
                    var item = DomainItems.SUKUNA_FINGER.get();
                    var remaining = new ItemStack(item,20);
                    for (int i=2;i<=20;i++) remaining = item.finishUsingItem(remaining,p.serverLevel(),p);
                    check(remaining.getCount()==1 && ProgressionService.fingers(p)==20,"each additional completed swallow spends one item");
                    check(item.finishUsingItem(remaining,p.serverLevel(),p).getCount()==1
                            && !ProgressionService.swallowFinger(p),"the 21st finger cannot be consumed");
                    for (var ability:SukunaProgression.values())
                        check(ProgressionService.unlocked(p,ability),"twenty fingers unlock "+ability);
                    check(TechniqueLoadoutService.change(p,TechniqueForm.SUKUNA)&&DomainService.selection(p)==DomainKind.SHRINE,
                            "selecting Sukuna activates the accumulated loadout");
                    p.setGameMode(GameType.CREATIVE);
                });
            }
            case 3 -> {
                if (!fullyMarked) return;
                check(ProgressionClient.fingers()==20, "entering Sukuna synchronizes the complete finger count and markings");
                if (mc.screen instanceof ProgressionClient.ProgressScreen) mc.setScreen(null);
                lifecycleStep++;
                server(mc, p -> p.teleportTo(p.server.getLevel(Level.NETHER), .5, 160, .5, 0, 0));
            }
            case 4 -> {
                if (mc.level.dimension() != Level.NETHER || !fullyMarked) return;
                check(true, "first-person Sukuna markings survive entering a new ClientLevel");
                lifecycleStep++;
                server(mc, p -> {
                    p.setGameMode(GameType.SURVIVAL);
                    p.kill();
                });
            }
            case 5 -> {
                if (mc.level.dimension() != Level.OVERWORLD || !mc.player.isAlive() || !fullyMarked || ProgressionClient.fingers()!=20) return;
                check(true, "Sukuna markings and swallowed fingers survive death and respawning in the overworld");
                lifecycleStep++;
                server(mc,p->{
                    slashTestPlayer=p;
                    p.teleportTo(p.serverLevel(),.5,-60,.5,0,0);
                    p.setNoGravity(true);
                    p.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
                    SlashWorldFixture.init(p);
                });
            }
            case 6 -> {
                if (slashGojo==null || mc.player.distanceToSqr(.5,-60,.5)>.1) return;
                key(GLFW.GLFW_KEY_Z,true);
                slashTestAt=ticks;
                lifecycleStep++;
            }
            case 7 -> {
                if (ticks-slashTestAt<14) return;
                check(DomainSeals.of(mc.player.getUUID(),0)!=null,"held Z displays the Enmaten seal");
                lifecycleStep++;
                server(mc,p->{
                    check(WorldSlashService.preparing(p)&&slashGojo.isAlive(),"a partial chant does not fire");
                    p.teleportTo(p.serverLevel(),1,-60,.5,0,0);
                });
            }
            case 8 -> {
                if (DomainSeals.of(mc.player.getUUID(),0)!=null) return;
                key(GLFW.GLFW_KEY_Z,false);
                slashTestAt=ticks;
                lifecycleStep++;
                server(mc,p->{
                    check(!WorldSlashService.preparing(p)&&slashGojo.isAlive(),"moving interrupts the chant");
                    check(BindingVowService.energy(p)<slashInitialEnergy-10,"interruption retains the preparation cost");
                    p.teleportTo(p.serverLevel(),.5,-60,.5,0,0);
                    ProgressionService.data(p).putFloat("Energy",slashInitialEnergy);
                });
            }
            case 9 -> {
                if(ticks-slashTestAt<8) return;
                key(GLFW.GLFW_KEY_Z,true);
                slashTestAt=ticks;
                lifecycleStep++;
            }
            case 10 -> {
                if(ticks-slashTestAt<64) return;
                key(GLFW.GLFW_KEY_Z,false);
                slashTestAt=ticks;
                lifecycleStep++;
            }
            case 11 -> {
                if(ticks-slashTestAt<8) return;
                lifecycleStep++;
                server(mc,p->{
                    check(!slashGojo.isAlive()&&!slashGojo.dangerTransformationRolled(),"World Slash kills full-health Infinity Gojo without awakening");
                    check(slashMiss.isAlive()&&slashCovered.isAlive(),"sidestepping or taking cover misses World Slash");
                    check(BindingVowService.energy(p)<slashInitialEnergy*.3f&&WorldSlashService.cooldown(p)>1700,
                            "completed slash uses most of the cursed energy bar and sets a 90 second cooldown");
                    WorldSlashService.toggleLoan(p);
                    check(!p.getPersistentData().getBoolean("uv_world_slash_loan_armed"),"loan cannot skip the existing cooldown");
                    p.getPersistentData().remove(SLASH_READY);
                    ProgressionService.data(p).putFloat("Energy",55);
                    slashLoanTarget=SlashWorldFixture.husk(p,.5,9);
                    WorldSlashService.toggleLoan(p);
                });
                slashTestAt=ticks;
            }
            case 12 -> {
                if(ticks-slashTestAt<10) return;
                check(WorldSlashClient.loanArmed(),"server synchronizes the armed vow to the HUD");
                tap(GLFW.GLFW_KEY_Z);
                lifecycleStep++;
                slashTestAt=ticks;
            }
            case 13 -> {
                if(ticks-slashTestAt<8) return;
                check(WorldSlashClient.loanUsed(),"spent loan is visible on client");
                lifecycleStep++;
                server(mc,p->{
                    check(p==slashTestPlayer&&!slashLoanTarget.isAlive(),"brief press releases the armed World Slash without a chant");
                    check(BindingVowService.energy(p)==0&&BindingVowService.burnout(p)>1100&&!TechniqueLoadoutService.passives(p),
                            "instant slash expends all energy and suspends passives for 60 seconds");
                    p.getPersistentData().remove(SLASH_READY);
                    p.getPersistentData().remove("uv_vow_burn");
                    ProgressionService.data(p).putFloat("Energy",55);
                    WorldSlashService.toggleLoan(p);
                    check(!p.getPersistentData().getBoolean("uv_world_slash_loan_armed"),"used one-time vow cannot be armed again");
                    var clone = new ServerPlayer(p.server,p.serverLevel(),p.getGameProfile());
                    WorldSlashService.clone(new net.minecraftforge.event.entity.player.PlayerEvent.Clone(clone,p,true));
                    check(clone.getPersistentData().getBoolean("uv_world_slash_loan_used"),"spent loan survives cloning");
                    LogUtils.getLogger().info("LOADOUT_TEST_COMPLETE checks={}",checks);
                    mc.execute(mc::stop);
                });
            }
        }
    }

    private static final class SlashWorldFixture {
        static void init(ServerPlayer p) {
            var level=p.serverLevel();
            check(!WorldSlashService.learned(p),"20 fingers alone do not teach the World Slash");
            var gojo=DomainEntities.STUDENT_GOJO.get().create(level);
            gojo.setNoAi(true);
            gojo.setNoGravity(true);
            gojo.moveTo(.5,-60,8.5,180,0);
            level.addFreshEntity(gojo);
            var observerPet=DomainEntities.MAHORAGA.get().create(level);
            observerPet.moveTo(2.5,-60,2.5,0,0);
            observerPet.setNoGravity(true);
            level.addFreshEntity(observerPet);
            observerPet.bind(p);
            var tag=new net.minecraft.nbt.CompoundTag();
            observerPet.saveWithoutId(tag);
            tag.putInt("Adaptation",MahoragaRules.setStage(0,MahoragaRules.Kind.INFINITY,4));
            tag.putInt("EmergenceAge",60);
            observerPet.readAdditionalSaveData(tag);
            p.setLastHurtMob(gojo);
            float health=gojo.getHealth();
            MahoragaService.spaceSlash(observerPet,gojo);
            check(gojo.getHealth()<health&&WorldSlashService.learned(p),"owned adapted Mahoraga lands a real cut on Infinity and teaches its observer");
            observerPet.discard();
            gojo.setHealth(gojo.getMaxHealth());
            gojo.invulnerableTime=0;
            slashMiss=DomainEntities.STUDENT_GOJO.get().create(level);
            slashMiss.setNoAi(true);
            slashMiss.moveTo(5.5,-60,9.5,180,0);
            level.addFreshEntity(slashMiss);
            level.setBlockAndUpdate(new net.minecraft.core.BlockPos(0,-59,14),net.minecraft.world.level.block.Blocks.OBSIDIAN.defaultBlockState());
            slashCovered=husk(p,.5,17);
            slashInitialEnergy=ProgressionRules.maximum(ProgressionService.xp(p));
            ProgressionService.data(p).putFloat("Energy",slashInitialEnergy);
            slashGojo=gojo;
        }

        static Husk husk(ServerPlayer p,double x,double z) {
            var target=new Husk(EntityType.HUSK,p.serverLevel());
            target.setNoAi(true);
            target.moveTo(x,-60,z,0,0);
            p.serverLevel().addFreshEntity(target);
            return target;
        }
    }
}
