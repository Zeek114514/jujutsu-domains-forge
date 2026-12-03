package dev.unlimitedvoid.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.logging.LogUtils;
import dev.unlimitedvoid.CursedToolWorkshop;
import dev.unlimitedvoid.CursedToolWorkshop.Action;
import dev.unlimitedvoid.CursedToolWorkshop.Blueprint;
import dev.unlimitedvoid.CursedToolWorkshop.Status;
import dev.unlimitedvoid.DomainItems;
import dev.unlimitedvoid.MissionStation;
import dev.unlimitedvoid.UnlimitedVoid;
import dev.unlimitedvoid.entity.StationCurse;
import dev.unlimitedvoid.network.MissionNetwork;
import dev.unlimitedvoid.server.CombatArtsService;
import dev.unlimitedvoid.server.ProgressionService;
import dev.unlimitedvoid.server.StationMissionService;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

import java.util.function.Consumer;

@Mod.EventBusSubscriber(modid = UnlimitedVoid.ID, value = Dist.CLIENT)
public final class StationMissionVisualTest {
    private static final BlockPos GATE = new BlockPos(0, 66, 27);
    private static final BlockPos TRAIN_ANCHOR = new BlockPos(-7, 65, 49);
    private static final BlockPos SERVICE_ANCHOR = new BlockPos(11, 65, 69);
    private static final BlockPos TRAIN_WINDOW = new BlockPos(-4, 67, 44);
    private static final BlockPos VAULT_SEAL = new BlockPos(0, 66, 23);
    private static final BlockPos VAULT_GATE = new BlockPos(0, 66, 26);
    private static final boolean SOUL_FOCUS = Boolean.getBoolean("uv.soulTrialFocus");
    private static Vec3 home;
    private static int ticks, checks;
    private static boolean started, openingCopy;
    private static float beforePulse;
    private static int startingXp, pulseSounds;
    private static int puppetTarget;
    private static Vec3 puppetBefore;

    private static void check(boolean result, String label) {
        if (!result) throw new AssertionError("STATION_FAIL " + label);
        checks++;
        LogUtils.getLogger().info("STATION_PASS {}", label);
    }

    private static void server(Minecraft mc, Consumer<ServerPlayer> task) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> {
            try {
                task.accept(server.getPlayerList().getPlayers().get(0));
            } catch (Throwable failure) {
                LogUtils.getLogger().error("STATION_FAIL", failure);
                mc.execute(mc::stop);
            }
        });
    }

    private static void openMenu() {
        KeyMapping.click(InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_M));
    }

    private static void clickMenu(Minecraft mc) {
        check(mc.screen instanceof MissionScreen, "M opens the mission menu");
        var button = mc.screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                .findFirst().orElseThrow();
        mc.screen.mouseClicked(button.getX() + 6, button.getY() + 6, 0);
    }

    private static Button button(Minecraft mc, String key) {
        return mc.screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                .filter(b -> b.getMessage().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents text
                        && text.getKey().equals(key)).findFirst().orElseThrow();
    }

    private static void click(Minecraft mc, Button button) {
        mc.screen.mouseClicked(button.getX() + 6, button.getY() + 6, 0);
    }

    private static StationCurse curse(ServerPlayer player) {
        return player.serverLevel().getEntitiesOfClass(StationCurse.class, player.getBoundingBox().inflate(100))
                .stream().filter(StationCurse::isAlive).findFirst().orElseThrow();
    }

    private static void strikeGuard(Minecraft mc) {
        var guard = mc.level.getEntitiesOfClass(StationCurse.class, mc.player.getBoundingBox().inflate(10)).stream()
                .findFirst().orElseThrow();
        check(guard.isCurrentlyGlowing(), "vault guardian visibly telegraphs its cast");
        mc.gameMode.attack(mc.player, guard);
    }

    private static void interactSeal(Minecraft mc) {
        mc.gameMode.useItemOn(mc.player, net.minecraft.world.InteractionHand.MAIN_HAND,
                new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(VAULT_SEAL),
                        net.minecraft.core.Direction.NORTH, VAULT_SEAL, false));
    }

    private static java.util.List<StationCurse> puppets(ServerPlayer player) {
        return player.serverLevel().getEntitiesOfClass(StationCurse.class, player.getBoundingBox().inflate(25));
    }

    private static void senseSoul(Minecraft mc) {
        var press = net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket.Action.PRESS_SHIFT_KEY;
        var release = net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket.Action.RELEASE_SHIFT_KEY;
        mc.getConnection().send(new net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket(mc.player, press));
        mc.gameMode.useItem(mc.player, net.minecraft.world.InteractionHand.MAIN_HAND);
        mc.getConnection().send(new net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket(mc.player, release));
    }

    private static void approachPuppet(ServerPlayer player, StationCurse puppet) {
        puppetTarget = puppet.getId();
        puppetBefore = puppet.position();
        player.teleportTo(puppet.getX(), 65, puppet.getZ() - 2);
    }

    @SubscribeEvent
    public static void pulse(net.minecraftforge.client.event.sound.PlaySoundEvent event) {
        if (Boolean.getBoolean("uv.stationTest") && event.getSound() != null
                && event.getSound().getLocation().getPath().equals("entity.warden.sonic_boom")) pulseSounds++;
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (!Boolean.getBoolean("uv.stationTest") || event.phase != TickEvent.Phase.END) return;
        var mc = Minecraft.getInstance();
        GLFW.glfwHideWindow(mc.getWindow().getWindow());
        if (!started && mc.screen instanceof TitleScreen) {
            started = true;
            if (new java.io.File(mc.gameDirectory, "saves/Mission-Station-QA/level.dat").isFile()) {
                openingCopy = true;
                mc.createWorldOpenFlows().loadLevel(mc.screen, "Mission-Station-QA");
                return;
            }
            mc.createWorldOpenFlows().createFreshLevel("Mission-Station-QA",
                    new LevelSettings("Mission Station QA", GameType.CREATIVE, false, Difficulty.PEACEFUL, true,
                            new GameRules(), WorldDataConfiguration.DEFAULT),
                    new WorldOptions(1220L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT)
                            .value().createWorldDimensions());
        }
        if (openingCopy && mc.screen instanceof net.minecraft.client.gui.screens.ConfirmScreen confirm
                && confirm.getTitle().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents title
                && title.getKey().equals("selectWorld.backupQuestion.experimental")) {
            for (var child : confirm.children()) {
                if (child instanceof Button button && button.getMessage().equals(net.minecraft.network.chat.CommonComponents.GUI_PROCEED)) {
                    button.onPress();
                    return;
                }
            }
        }
        if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null) return;
        ticks++;

        if (ticks == 80) server(mc, player -> {
            player.serverLevel().getGameRules().getRule(GameRules.RULE_NATURAL_REGENERATION).set(false, player.server);
            player.server.setDifficulty(Difficulty.PEACEFUL, true);
            player.setGameMode(GameType.CREATIVE);
            var spawn = player.serverLevel().getSharedSpawnPos();
            var entrance = player.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.decoration.ArmorStand.class,
                    new net.minecraft.world.phys.AABB(spawn).inflate(16),
                    stand -> stand.getTags().contains(dev.unlimitedvoid.server.StationTestEntrance.TAG));
            if (openingCopy) check(entrance.size() == 1, "one test entrance generated at the existing world spawn");
            home = openingCopy ? entrance.get(0).position().add(0, 0, -2) : new Vec3(2.5, -60, 3.5);
            player.connection.teleport(home.x, home.y, home.z, 37, 12);
            player.getInventory().clearContent();
            player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).remove("uv_station_first_clear");
            player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).remove("uv_playful_cloud_blueprint");
            player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).remove("uv_seal_vault_cleared");
            player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).remove("uv_soul_puppet_cleared");
            player.getInventory().setItem(0, new ItemStack(Items.ECHO_SHARD));
            check(CursedToolWorkshop.request(player, Action.UNLOCK).status() == Status.COMPLETE_MISSION
                    && player.getInventory().countItem(Items.ECHO_SHARD) == 1, "a found shard cannot bypass the mission");
            StationMissionService.request(player, MissionNetwork.MissionAction.VAULT);
            check(player.level().dimension() == Level.OVERWORLD
                            && CursedToolWorkshop.request(player, Blueprint.SPEAR, Action.FORGE).status() == Status.COMPLETE_VAULT,
                    "the vault and spear blueprint are gated by the proper missions");
            check(CursedToolWorkshop.request(player, Blueprint.SOUL, Action.FORGE).status() == Status.COMPLETE_SOUL,
                    "the soul blueprint cannot be forged before the trial");
            player.getInventory().clearContent();
            startingXp = ProgressionService.xp(player);
            if (SOUL_FOCUS) {
                var persistent = player.getPersistentData();
                var data = persistent.getCompound(Player.PERSISTED_NBT_TAG);
                data.putBoolean("uv_station_first_clear", true);
                data.putBoolean("uv_seal_vault_cleared", true);
                persistent.put(Player.PERSISTED_NBT_TAG, data);
                player.getInventory().setItem(1, new ItemStack(DomainItems.INVERTED_SPEAR.get()));
                player.setGameMode(GameType.SURVIVAL);
                player.setHealth(player.getMaxHealth());
            }
        });
        if (ticks == 100) {
            check(Math.abs(mc.player.getYRot() - 37) < .1 && Math.abs(mc.player.getXRot() - 12) < .1,
                    "entry fixture sets the client view direction");
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            if (SOUL_FOCUS) {
                ticks = 1400;
                openMenu();
                return;
            }
            if (!openingCopy) openMenu();
        }
        if (ticks == 112) {
            Screenshot.grab(mc.gameDirectory, "station-menu.png", mc.getMainRenderTarget(), c -> {});
            if (openingCopy) {
                var entrance = mc.level.getEntitiesOfClass(net.minecraft.world.entity.decoration.ArmorStand.class,
                        mc.player.getBoundingBox().inflate(6), stand -> stand.hasCustomName()
                                && stand.getCustomName().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents title
                                && title.getKey().equals("mission.unlimitedvoid.station.test_entrance")).stream().findFirst().orElseThrow();
                mc.gameMode.interact(mc.player, entrance, net.minecraft.world.InteractionHand.MAIN_HAND);
            } else clickMenu(mc);
        }
        if (ticks == 170) server(mc, player -> {
            var level = player.serverLevel();
            check(level.dimension() == MissionStation.DIMENSION, "menu enters the separate Forge dimension");
            check(level.getBlockState(GATE).isAir(), "Curtain open during investigation");
            check(level.getBlockState(TRAIN_WINDOW).is(Blocks.GRAY_STAINED_GLASS), "train windows generated");
            check(level.getBlockState(new BlockPos(0, -60, 0)).isAir(), "dimension has no overworld terrain");
            for (Vec3 foot : new Vec3[]{new Vec3(.5,65,7.5), new Vec3(.5,65,27.5),
                    new Vec3(-3.5,65,36.5), new Vec3(-4.5,65,36.5),
                    new Vec3(-6.5,65,47.5), new Vec3(9.5,65,61.5), new Vec3(11.5,65,67.5)}) {
                var relocated = player.getBoundingBox().move(foot.subtract(player.position()));
                check(level.noCollision(player, relocated)
                                && !level.getBlockState(BlockPos.containing(foot).below()).getCollisionShape(level,BlockPos.containing(foot).below()).isEmpty(),
                        "station route has supported clearance at " + foot);
            }
        });
        if (ticks == 180) Screenshot.grab(mc.gameDirectory, "station-entrance.png", mc.getMainRenderTarget(), c -> {});
        if (ticks == 190) server(mc, player -> player.teleportTo(-6.5, 65, 37.5));
        if (ticks == 210) server(mc, player -> {
            check(player.serverLevel().getBlockState(GATE).is(Blocks.BLACK_STAINED_GLASS), "boarding seals the Curtain");
            player.teleportTo(-5.5, 65, 49.5);
        });
        if (ticks == 230) server(mc, player -> {
            check(player.serverLevel().getBlockState(TRAIN_ANCHOR).is(Blocks.SMOOTH_BASALT), "train anchor disabled");
            check(player.serverLevel().getEntitiesOfClass(StationCurse.class, player.getBoundingBox().inflate(90)).isEmpty(),
                    "one anchor cannot spawn the boss");
            player.teleportTo(11.5, 65, 67.5);
        });
        if (ticks == 250) server(mc, player -> {
            check(player.serverLevel().getBlockState(SERVICE_ANCHOR).is(Blocks.SMOOTH_BASALT), "service anchor disabled");
            var curse = curse(player);
            check(curse.getHealth() == 128 && player.serverLevel().getDifficulty() == Difficulty.PEACEFUL,
                    "boss spawns at full health in Peaceful");
            player.setGameMode(GameType.SURVIVAL);
            player.teleportTo(1.5, 65, 45.5);
            player.setYRot(0);
            player.setHealth(player.getMaxHealth());
        });
        if (ticks == 270) Screenshot.grab(mc.gameDirectory, "station-platform.png", mc.getMainRenderTarget(), c -> {});
        if (ticks == 332) server(mc, player -> {
            check(curse(player).isAlive(), "boss survives Peaceful despawn checks");
            check(player.getHealth() <= 10, "telegraphed rush hits a stationary survival player");
            player.setGameMode(GameType.CREATIVE);
            player.setDeltaMovement(Vec3.ZERO);
        });
        if (ticks == 435) server(mc, player -> {
            player.setHealth(20);
            player.teleportTo(1.5, 65, 45.5);
            check(CombatArtsService.simple(player), "Simple Domain can be prepared against sure-hit");
            player.setGameMode(GameType.SURVIVAL);
            beforePulse = player.getHealth();
        });
        if (ticks == 510) {
            check(pulseSounds == 1, "the native sure-hit attack actually fired");
            server(mc, player -> {
                check(curse(player).distanceToSqr(player) < 24 * 24 && CombatArtsService.guarded(player)
                                && player.getHealth() == beforePulse,
                        "standing inside the attack radius with Simple Domain absorbs the sure-hit");
            player.setGameMode(GameType.CREATIVE);
                curse(player).hurt(player.serverLevel().damageSources().playerAttack(player), 200);
            });
        }
        if (ticks == 530) server(mc, player -> {
            check(player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getBoolean("uv_station_first_clear"), "first clear persisted");
            check(player.getInventory().countItem(Items.ECHO_SHARD) == 1 && ProgressionService.xp(player) == startingXp + 60,
                    "first clear grants the reward and technique experience");
            check(player.serverLevel().getBlockState(GATE).isAir(), "clear reopens the exit");
            player.serverLevel().removeBlock(TRAIN_WINDOW, false);
            player.teleportTo(.5, 65, 7.5);
        });
        if (ticks == 554) server(mc, player -> {
            check(player.level().dimension() == Level.OVERWORLD && player.position().distanceToSqr(home) < .001,
                    "exit returns to the original dimension and coordinates");
            check(Math.abs(player.getYRot() - 37) < .1 && Math.abs(player.getXRot() - 12) < .1, "exit restores view direction");
        });
        if (ticks == 560) openMenu();
        if (ticks == 570) clickMenu(mc);
        if (ticks == 620) server(mc, player -> {
            check(player.serverLevel().getBlockState(TRAIN_WINDOW).is(Blocks.GRAY_STAINED_GLASS), "re-entry restores damaged station blocks");
            check(player.serverLevel().getBlockState(TRAIN_ANCHOR).is(Blocks.CRYING_OBSIDIAN)
                    && player.serverLevel().getBlockState(SERVICE_ANCHOR).is(Blocks.CRYING_OBSIDIAN), "re-entry restores both anchors");
            player.teleportTo(-6.5, 65, 41.5);
        });
        if (ticks == 630) server(mc, player -> player.teleportTo(-5.5, 65, 49.5));
        if (ticks == 640) server(mc, player -> player.teleportTo(11.5, 65, 67.5));
        if (ticks == 660) server(mc, player -> curse(player).hurt(player.serverLevel().damageSources().playerAttack(player), 200));
        if (ticks == 681) server(mc, player -> {
            check(player.getInventory().countItem(Items.ECHO_SHARD) == 1 && ProgressionService.xp(player) == startingXp + 60,
                    "repeat clear gives no duplicate first-clear reward");
        });
        if (ticks == 690) openMenu();
        if (ticks == 702) clickMenu(mc);
        if (ticks == 750) server(mc, player -> {
            check(player.level().dimension() == Level.OVERWORLD && player.position().distanceToSqr(home) < .001, "menu leaves from anywhere in the station");
        });
        if (ticks == 765) openMenu();
        if (ticks == 775) clickMenu(mc);
        if (ticks == 840) server(mc, player -> {
            check(player.level().dimension() == MissionStation.DIMENSION, "defeat fixture entered the station");
            player.setGameMode(GameType.SURVIVAL);
            player.hurt(player.damageSources().fellOutOfWorld(), 1000);
            check(player.isAlive() && player.level().dimension() == Level.OVERWORLD
                    && player.getInventory().countItem(Items.ECHO_SHARD) == 1, "defeat returns the player alive with inventory");
        });
        if (ticks == 862) openMenu();
        if (ticks == 872) click(mc, button(mc, "screen.unlimitedvoid.workshop"));
        if (ticks == 890) {
            check(mc.screen instanceof WorkshopScreen, "the M menu opens the workshop");
            var unlock = button(mc, "workshop.unlimitedvoid.unlock");
            check(unlock.active, "returning with the first-clear shard enables the unlock button");
            Screenshot.grab(mc.gameDirectory, "workshop-blueprint.png", mc.getMainRenderTarget(), c -> {});
            click(mc, unlock);
        }
        if (ticks == 920) server(mc, player -> {
            var inventory = player.getInventory();
            check(inventory.countItem(Items.ECHO_SHARD) == 0
                            && CursedToolWorkshop.request(player, Action.STATUS).status() == Status.NEED_MATERIALS,
                    "unlock consumes one shard and switches to material requirements");
            inventory.setItem(0, new ItemStack(Items.ECHO_SHARD));
            check(CursedToolWorkshop.request(player, Action.UNLOCK).result() == CursedToolWorkshop.Result.NONE
                            && inventory.countItem(Items.ECHO_SHARD) == 1, "duplicate unlock does not charge another shard");
            check(CursedToolWorkshop.request(player, Action.FORGE).status() == Status.NEED_MATERIALS
                            && inventory.countItem(DomainItems.PLAYFUL_CLOUD.get()) == 0, "direct forge request cannot bypass costs");
            for (int slot = 0; slot < inventory.items.size(); slot++) inventory.setItem(slot, new ItemStack(Items.DIRT, 64));
            inventory.setItem(0, new ItemStack(Items.BLAZE_ROD, 4));
            inventory.setItem(1, new ItemStack(Items.CHAIN, 3));
            inventory.setItem(2, new ItemStack(Items.NETHERITE_SCRAP, 2));
            player.containerMenu.broadcastChanges();
        });
        if (ticks == 950) {
            check(!button(mc, "workshop.unlimitedvoid.forge").active, "full inventory disables the forge button");
            MissionNetwork.workshop(Action.FORGE);
        }
        if (ticks == 970) server(mc, player -> {
            var inventory = player.getInventory();
            check(inventory.countItem(Items.BLAZE_ROD) == 4 && inventory.countItem(Items.CHAIN) == 3
                            && inventory.countItem(Items.NETHERITE_SCRAP) == 2
                            && inventory.countItem(DomainItems.PLAYFUL_CLOUD.get()) == 0,
                    "full inventory rejects forging without consuming any materials");
            inventory.setItem(0, new ItemStack(Items.BLAZE_ROD, 2));
            inventory.setItem(2, new ItemStack(Items.NETHERITE_SCRAP));
            inventory.setItem(10, new ItemStack(Items.BLAZE_ROD, 2));
            player.containerMenu.broadcastChanges();
        });
        if (ticks == 1000) {
            var forge = button(mc, "workshop.unlimitedvoid.forge");
            check(forge.active, "forge can place the result in a slot emptied by payment");
            Screenshot.grab(mc.gameDirectory, "workshop-forge.png", mc.getMainRenderTarget(), c -> {});
            click(mc, forge);
        }
        if (ticks == 1030) server(mc, player -> {
            var inventory = player.getInventory();
            check(inventory.countItem(DomainItems.PLAYFUL_CLOUD.get()) == 1
                            && inventory.countItem(Items.BLAZE_ROD) == 1 && inventory.countItem(Items.CHAIN) == 1
                            && inventory.countItem(Items.NETHERITE_SCRAP) == 0, "forge produces standard Playful Cloud and consumes the exact recipe across stacks");
            player.server.getPlayerList().saveAll();
            var path = player.server.getWorldPath(net.minecraft.world.level.storage.LevelResource.PLAYER_DATA_DIR)
                    .resolve(player.getUUID() + ".dat");
            try {
                var saved = net.minecraft.nbt.NbtIo.readCompressed(path.toFile());
                check(saved.getCompound("ForgeData").getCompound(Player.PERSISTED_NBT_TAG)
                        .getBoolean("uv_playful_cloud_blueprint"), "workshop unlock is written to the player's save data");
            } catch (java.io.IOException failure) {
                throw new java.io.UncheckedIOException(failure);
            }
            for (int slot = 0; slot < inventory.items.size(); slot++) {
                if (inventory.getItem(slot).isEmpty()) inventory.setItem(slot, new ItemStack(Items.DIRT, 64));
            }
            player.containerMenu.broadcastChanges();
        });
        if (ticks == 1048) {
            mc.screen.onClose();
            click(mc, button(mc, "mission.unlimitedvoid.vault.title"));
        }
        if (ticks == 1070) server(mc, player -> {
            check(player.level().dimension() == Level.OVERWORLD, "vault entrance leaves a full inventory intact");
            player.getInventory().setItem(3, ItemStack.EMPTY);
            player.getInventory().selected = 3;
            player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket(3));
            player.setHealth(player.getMaxHealth());
        });
        if (ticks == 1080) openMenu();
        if (ticks == 1094) click(mc, button(mc, "mission.unlimitedvoid.vault.title"));
        if (ticks == 1150) server(mc, player -> {
            check(player.level().dimension() == MissionStation.DIMENSION
                            && player.getMainHandItem().is(DomainItems.INVERTED_SPEAR.get()),
                    "clicking the vault entry teleports the player and lends a real spear");
            check(player.serverLevel().getBlockState(VAULT_GATE).is(Blocks.TINTED_GLASS), "seal gate starts closed");
            player.teleportTo(.5, 65, 21.5);
        });
        if (ticks == 1164) interactSeal(mc);
        if (ticks == 1175) server(mc, player -> {
            check(!StationMissionService.vaultCleared(player)
                            && player.serverLevel().getBlockState(VAULT_SEAL).is(Blocks.CRYING_OBSIDIAN),
                    "the spear alone cannot release the seal before the interrupts");
            player.teleportTo(.5, 65, 14.2);
        });
        if (ticks == 1184) {
            Screenshot.grab(mc.gameDirectory, "vault-guard.png", mc.getMainRenderTarget(), c -> {});
            strikeGuard(mc);
        }
        if (ticks == 1198) server(mc, player ->
                check(!curse(player).isCurrentlyGlowing(), "a real player attack with the spear interrupts the active cast"));
        if (ticks == 1226) strikeGuard(mc);
        if (ticks == 1243) server(mc, player -> {
            check(player.serverLevel().getEntitiesOfClass(StationCurse.class, player.getBoundingBox().inflate(18)).isEmpty(),
                    "the second interrupt defeats the guard without a damage race");
            player.teleportTo(.5, 65, 21.5);
        });
        if (ticks == 1254) interactSeal(mc);
        if (ticks == 1275) {
            Screenshot.grab(mc.gameDirectory, "vault-rescue.png", mc.getMainRenderTarget(), c -> {});
            server(mc, player -> {
                check(StationMissionService.vaultCleared(player)
                                && player.serverLevel().getBlockState(VAULT_SEAL).isAir()
                                && player.serverLevel().getBlockState(VAULT_GATE).isAir(),
                        "using the spear on the seal rescues the captive and persists the blueprint unlock");
                player.teleportTo(.5, 65, 7.5);
            });
        }
        if (ticks == 1305) server(mc, player -> {
            var inventory = player.getInventory();
            check(player.level().dimension() == Level.OVERWORLD && player.position().distanceToSqr(home) < .001
                            && inventory.countItem(DomainItems.INVERTED_SPEAR.get()) == 0
                            && inventory.countItem(DomainItems.PLAYFUL_CLOUD.get()) == 1,
                    "returning withdraws the loan and preserves other inventory");
            inventory.setItem(4, new ItemStack(Items.OBSIDIAN, 4));
            inventory.setItem(5, new ItemStack(Items.CHAIN));
            inventory.setItem(6, new ItemStack(Items.NETHERITE_SCRAP, 2));
            inventory.setItem(1, ItemStack.EMPTY);
            player.containerMenu.broadcastChanges();
        });
        if (ticks == 1320) openMenu();
        if (ticks == 1332) click(mc, button(mc, "screen.unlimitedvoid.workshop"));
        if (ticks == 1344) click(mc, button(mc, "workshop.unlimitedvoid.tab.spear"));
        if (ticks == 1370) {
            var forge = button(mc, "workshop.unlimitedvoid.forge_spear");
            check(forge.active, "switching to the spear blueprint enables forging after rescue");
            Screenshot.grab(mc.gameDirectory, "vault-spear-blueprint.png", mc.getMainRenderTarget(), c -> {});
            click(mc, forge);
        }
        if (ticks == 1390) server(mc, player -> {
            var inventory = player.getInventory();
            var spear = inventory.items.stream().filter(stack -> stack.is(DomainItems.INVERTED_SPEAR.get()))
                    .findFirst().orElse(ItemStack.EMPTY);
            check(!spear.isEmpty() && !spear.hasCustomHoverName() && !StationMissionService.expiredLoan(player, spear)
                            && inventory.countItem(Items.OBSIDIAN) == 0 && inventory.countItem(Items.CHAIN) == 0
                            && inventory.countItem(Items.NETHERITE_SCRAP) == 0,
                    "spear forge returns the permanent item and takes the stated recipe");
            inventory.setItem(3, ItemStack.EMPTY);
            inventory.selected = 3;
            player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket(3));
        });
        if (ticks == 1410) {
            if (mc.screen instanceof WorkshopScreen) mc.screen.onClose();
            click(mc, button(mc, "mission.unlimitedvoid.soul.title"));
        }
        if (ticks == 1450) server(mc, player -> {
            var puppets = puppets(player);
            var inventory = player.getInventory();
            check(player.level().dimension() == MissionStation.DIMENSION
                            && inventory.countItem(DomainItems.SPLIT_SOUL_KATANA.get()) == 1,
                    "the soul trial enters its own room and lends a real katana");
            int loan = java.util.stream.IntStream.range(0, inventory.items.size())
                    .filter(slot -> inventory.getItem(slot).is(DomainItems.SPLIT_SOUL_KATANA.get())).findFirst().orElseThrow();
            var katana = inventory.getItem(loan);
            inventory.setItem(loan, inventory.getItem(3));
            inventory.setItem(3, katana);
            inventory.selected = 3;
            player.containerMenu.broadcastChanges();
            player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket(3));
            check(puppets.size() == 3 && puppets.stream().noneMatch(StationCurse::isCurrentlyGlowing)
                            && puppets.stream().map(puppet -> puppet.getName().getString()).distinct().count() == 1,
                    "the soul trial spawns three indistinguishable puppets, found " + puppets.size());
            approachPuppet(player, puppets.get(0));
        });
        if (ticks == 1470) mc.gameMode.attack(mc.player, java.util.Objects.requireNonNull(mc.level.getEntity(puppetTarget)));
        if (ticks == 1484) server(mc, player -> {
            var puppet = player.serverLevel().getEntity(puppetTarget);
            check(puppet != null && puppet.distanceToSqr(puppetBefore) > 4 && !StationMissionService.soulCleared(player),
                    "a blind swing moves the puppets without granting completion");
            player.teleportTo(.5, 65, 9.5);
        });
        if (ticks == 1500) senseSoul(mc);
        if (ticks == 1515) {
            check(mc.level.getEntitiesOfClass(StationCurse.class, mc.player.getBoundingBox().inflate(20)).stream()
                            .filter(StationCurse::isCurrentlyGlowing).count() == 1,
                    "real sneak-use reveals exactly one puppet to the client");
            Screenshot.grab(mc.gameDirectory, "soul-trial-sight.png", mc.getMainRenderTarget(), c -> {});
        }
        if (ticks == 1605) server(mc, player ->
                check(puppets(player).stream().noneMatch(StationCurse::isCurrentlyGlowing),
                        "the soul outline fades after the short reveal window"));
        if (ticks == 1640) senseSoul(mc);
        if (ticks == 1655) server(mc, player -> {
            check(puppets(player).stream().filter(StationCurse::isCurrentlyGlowing).count() == 1, "soul sight can be reused");
            approachPuppet(player, puppets(player).stream().filter(puppet -> !puppet.isCurrentlyGlowing()).findFirst().orElseThrow());
        });
        if (ticks == 1670) mc.gameMode.attack(mc.player, java.util.Objects.requireNonNull(mc.level.getEntity(puppetTarget)));
        if (ticks == 1688) server(mc, player -> {
            var decoy = player.serverLevel().getEntity(puppetTarget);
            check(decoy != null && decoy.distanceToSqr(puppetBefore) > 4
                            && puppets(player).stream().noneMatch(StationCurse::isCurrentlyGlowing)
                            && !StationMissionService.soulCleared(player), "a decoy swaps positions and ends the current reveal");
        });
        if (ticks == 1710) senseSoul(mc);
        if (ticks == 1725) server(mc, player ->
                approachPuppet(player, puppets(player).stream().filter(StationCurse::isCurrentlyGlowing).findFirst().orElseThrow()));
        if (ticks == 1740) mc.gameMode.attack(mc.player, java.util.Objects.requireNonNull(mc.level.getEntity(puppetTarget)));
        if (ticks == 1760) server(mc, player -> {
            check(StationMissionService.soulCleared(player) && puppets(player).isEmpty(),
                    "striking the revealed true body clears the trial and persists its unlock");
            player.teleportTo(.5, 65, 7.5);
        });
        if (ticks == 1790) server(mc, player -> {
            var inventory = player.getInventory();
            check(player.level().dimension() == Level.OVERWORLD && player.position().distanceToSqr(home) < .001
                            && inventory.countItem(DomainItems.SPLIT_SOUL_KATANA.get()) == 0
                            && inventory.countItem(DomainItems.INVERTED_SPEAR.get()) == 1,
                    "leaving the soul trial reclaims its loan and keeps the earned spear");
            inventory.setItem(4, new ItemStack(Items.ENDER_EYE));
            inventory.setItem(5, new ItemStack(Items.STRING, 2));
            inventory.setItem(6, new ItemStack(Items.NETHERITE_SCRAP, 2));
            player.containerMenu.broadcastChanges();
        });
        if (ticks == 1820) openMenu();
        if (ticks == 1832) click(mc, button(mc, "screen.unlimitedvoid.workshop"));
        if (ticks == 1844) click(mc, button(mc, "workshop.unlimitedvoid.tab.soul"));
        if (ticks == 1870) {
            var forge = button(mc, "workshop.unlimitedvoid.forge_soul");
            check(forge.active, "clearing the soul trial enables the katana recipe");
            Screenshot.grab(mc.gameDirectory, "soul-trial-workshop.png", mc.getMainRenderTarget(), c -> {});
            click(mc, forge);
        }
        if (ticks == 1890) server(mc, player -> {
            var inventory = player.getInventory();
            var katana = inventory.items.stream().filter(stack -> stack.is(DomainItems.SPLIT_SOUL_KATANA.get()))
                    .findFirst().orElse(ItemStack.EMPTY);
            check(!katana.isEmpty() && !katana.hasCustomHoverName() && !StationMissionService.expiredLoan(player, katana)
                            && inventory.countItem(Items.ENDER_EYE) == 0 && inventory.countItem(Items.STRING) == 0
                            && inventory.countItem(Items.NETHERITE_SCRAP) == 0,
                    "katana forge consumes the exact recipe and returns the permanent katana");
        });
        if (ticks == 1915) {
            LogUtils.getLogger().info("STATION_TEST_COMPLETE checks={}", checks);
            mc.stop();
        }
    }
}
