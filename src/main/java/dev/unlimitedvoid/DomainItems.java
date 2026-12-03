package dev.unlimitedvoid;

import net.minecraft.world.item.*;
import net.minecraftforge.registries.*;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=UnlimitedVoid.ID,bus=Mod.EventBusSubscriber.Bus.MOD)
public final class DomainItems {
    public static final DeferredRegister<Item> ITEMS=DeferredRegister.create(ForgeRegistries.ITEMS,UnlimitedVoid.ID);
    public static final RegistryObject<Item> INVERTED_SPEAR=ITEMS.register("inverted_spear_of_heaven",()->new dev.unlimitedvoid.item.CursedToolItem(dev.unlimitedvoid.item.CursedToolItem.Kind.SPEAR));
    public static final RegistryObject<Item> SPLIT_SOUL_KATANA=ITEMS.register("split_soul_katana",()->new dev.unlimitedvoid.item.CursedToolItem(dev.unlimitedvoid.item.CursedToolItem.Kind.SOUL));
    public static final RegistryObject<Item> PLAYFUL_CLOUD=ITEMS.register("playful_cloud",()->new dev.unlimitedvoid.item.CursedToolItem(dev.unlimitedvoid.item.CursedToolItem.Kind.CLOUD));
    public static final RegistryObject<Item> STUDENT_GOJO=ITEMS.register("student_gojo_spawn_egg",()->new ForgeSpawnEggItem(DomainEntities.STUDENT_GOJO,0x182033,0xf0f3ff,new Item.Properties()));
    public static final RegistryObject<Item> SUKUNA_16=ITEMS.register("sukuna_16_spawn_egg",()->new ForgeSpawnEggItem(DomainEntities.SUKUNA_16,0x951f32,0xd99b95,new Item.Properties()));
    public static final RegistryObject<Item> SHINJUKU_GOJO=ITEMS.register("shinjuku_gojo_spawn_egg",()->new ForgeSpawnEggItem(DomainEntities.SHINJUKU_GOJO,0x20252c,0xdde3f3,new Item.Properties()));
    public static final RegistryObject<Item> TRUE_SUKUNA=ITEMS.register("true_sukuna_spawn_egg",()->new ForgeSpawnEggItem(DomainEntities.TRUE_SUKUNA,0xe2ad93,0x542f3b,new Item.Properties()));
    public static final RegistryObject<Item> AWAKENED_GOJO=ITEMS.register("awakened_gojo_spawn_egg",()->new ForgeSpawnEggItem(DomainEntities.AWAKENED_GOJO,0xf5f1f8,0x7185c2,new Item.Properties()));
    public static final RegistryObject<Item> MEGUMI_SUKUNA=ITEMS.register("megumi_sukuna_spawn_egg",()->new ForgeSpawnEggItem(DomainEntities.MEGUMI_SUKUNA,0x171b23,0xe5d9cf,new Item.Properties()));
    public static final RegistryObject<Item> MAHORAGA=ITEMS.register("mahoraga_spawn_egg",()->new ForgeSpawnEggItem(DomainEntities.MAHORAGA,0xdedbd0,0x9c7c42,new Item.Properties()));
    public static final RegistryObject<Item> INNOCENT_SUN_DOG=ITEMS.register("innocent_sun_dog_spawn_egg",()->new ForgeSpawnEggItem(DomainEntities.INNOCENT_SUN_DOG,0x4c5433,0x1d2d4c,new Item.Properties()));
    public static final RegistryObject<Item> SUN_DOG_SERVANT=ITEMS.register("sun_dog_servant_spawn_egg",()->new ForgeSpawnEggItem(DomainEntities.SUN_DOG_SERVANT,0x1c1a19,0xe99b4e,new Item.Properties()));
    public static final RegistryObject<Item> TOJI=ITEMS.register("toji_spawn_egg",()->new ForgeSpawnEggItem(DomainEntities.TOJI,0x202326,0xd5c8b3,new Item.Properties()));
    public static final RegistryObject<Item> RAMPAGING_TOJI=ITEMS.register("rampaging_toji_spawn_egg",()->new ForgeSpawnEggItem(DomainEntities.RAMPAGING_TOJI,0x202326,0xa12230,new Item.Properties()));
    public static final RegistryObject<Item> BLINDFOLD=ITEMS.register("blindfold",()->new Item(new Item.Properties().stacksTo(16)));
    public static final RegistryObject<Item> SUKUNA_FINGER=ITEMS.register("sukuna_finger",dev.unlimitedvoid.item.SukunaFingerItem::new);
    public static final DeferredRegister<CreativeModeTab> TABS=DeferredRegister.create(Registries.CREATIVE_MODE_TAB,UnlimitedVoid.ID);
    public static final RegistryObject<CreativeModeTab> JUJUTSU_TAB=TABS.register("jujutsu_domains",()->CreativeModeTab.builder()
        .title(Component.translatable("itemGroup.unlimitedvoid.jujutsu_domains"))
        .icon(()->new ItemStack(BLINDFOLD.get()))
        .displayItems((parameters,output)->{output.accept(TOJI.get());output.accept(RAMPAGING_TOJI.get());output.accept(STUDENT_GOJO.get());output.accept(AWAKENED_GOJO.get());output.accept(SHINJUKU_GOJO.get());output.accept(SUKUNA_16.get());output.accept(MEGUMI_SUKUNA.get());output.accept(TRUE_SUKUNA.get());output.accept(MAHORAGA.get());output.accept(INNOCENT_SUN_DOG.get());output.accept(SUN_DOG_SERVANT.get());output.accept(BLINDFOLD.get());output.accept(SUKUNA_FINGER.get());output.accept(INVERTED_SPEAR.get());output.accept(SPLIT_SOUL_KATANA.get());output.accept(PLAYFUL_CLOUD.get());}).build());
}
