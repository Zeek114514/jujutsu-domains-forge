package dev.unlimitedvoid;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraftforge.common.loot.IGlobalLootModifier;
import net.minecraftforge.common.loot.LootModifier;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

final class SukunaFingerLoot extends LootModifier {
    static final DeferredRegister<Codec<? extends IGlobalLootModifier>> TYPES =
            DeferredRegister.create(ForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, UnlimitedVoid.ID);
    private static final Codec<SukunaFingerLoot> CODEC =
            RecordCodecBuilder.create(instance -> codecStart(instance).apply(instance, SukunaFingerLoot::new));

    static {
        TYPES.register("sukuna_finger", () -> CODEC);
    }

    private SukunaFingerLoot(LootItemCondition[] conditions) {
        super(conditions);
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
        loot.add(new ItemStack(DomainItems.SUKUNA_FINGER.get()));
        return loot;
    }

    @Override
    public Codec<? extends IGlobalLootModifier> codec() {
        return CODEC;
    }
}
