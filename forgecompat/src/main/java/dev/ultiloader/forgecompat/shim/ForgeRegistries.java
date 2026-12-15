package dev.ultiloader.forgecompat.shim;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Stand-in for Forge's {@code ForgeRegistries}: the vanilla registries Forge exposed, as {@link IForgeRegistry} views. */
public final class ForgeRegistries {
    private ForgeRegistries() {}

    public static final IForgeRegistry<net.minecraft.world.level.block.Block> BLOCKS = new RegistryWrapper<>(BuiltInRegistries.BLOCK);
    public static final IForgeRegistry<net.minecraft.world.level.material.Fluid> FLUIDS = new RegistryWrapper<>(BuiltInRegistries.FLUID);
    public static final IForgeRegistry<net.minecraft.world.item.Item> ITEMS = new RegistryWrapper<>(BuiltInRegistries.ITEM);
    public static final IForgeRegistry<net.minecraft.world.effect.MobEffect> MOB_EFFECTS = new RegistryWrapper<>(BuiltInRegistries.MOB_EFFECT);
    public static final IForgeRegistry<net.minecraft.sounds.SoundEvent> SOUND_EVENTS = new RegistryWrapper<>(BuiltInRegistries.SOUND_EVENT);
    public static final IForgeRegistry<net.minecraft.world.item.alchemy.Potion> POTIONS = new RegistryWrapper<>(BuiltInRegistries.POTION);
    public static final IForgeRegistry<net.minecraft.world.entity.EntityType<?>> ENTITY_TYPES = new RegistryWrapper<>(BuiltInRegistries.ENTITY_TYPE);
    public static final IForgeRegistry<net.minecraft.world.level.block.entity.BlockEntityType<?>> BLOCK_ENTITY_TYPES = new RegistryWrapper<>(BuiltInRegistries.BLOCK_ENTITY_TYPE);
    public static final IForgeRegistry<net.minecraft.core.particles.ParticleType<?>> PARTICLE_TYPES = new RegistryWrapper<>(BuiltInRegistries.PARTICLE_TYPE);
    public static final IForgeRegistry<net.minecraft.world.inventory.MenuType<?>> MENU_TYPES = new RegistryWrapper<>(BuiltInRegistries.MENU);
    public static final IForgeRegistry<net.minecraft.world.item.crafting.RecipeType<?>> RECIPE_TYPES = new RegistryWrapper<>(BuiltInRegistries.RECIPE_TYPE);
    public static final IForgeRegistry<net.minecraft.world.item.crafting.RecipeSerializer<?>> RECIPE_SERIALIZERS = new RegistryWrapper<>(BuiltInRegistries.RECIPE_SERIALIZER);
    public static final IForgeRegistry<net.minecraft.world.entity.ai.attributes.Attribute> ATTRIBUTES = new RegistryWrapper<>(BuiltInRegistries.ATTRIBUTE);
    public static final IForgeRegistry<net.minecraft.stats.StatType<?>> STAT_TYPES = new RegistryWrapper<>(BuiltInRegistries.STAT_TYPE);
    public static final IForgeRegistry<net.minecraft.commands.synchronization.ArgumentTypeInfo<?, ?>> COMMAND_ARGUMENT_TYPES = new RegistryWrapper<>(BuiltInRegistries.COMMAND_ARGUMENT_TYPE);
    public static final IForgeRegistry<net.minecraft.world.entity.npc.VillagerProfession> VILLAGER_PROFESSIONS = new RegistryWrapper<>(BuiltInRegistries.VILLAGER_PROFESSION);
    public static final IForgeRegistry<net.minecraft.world.entity.ai.village.poi.PoiType> POI_TYPES = new RegistryWrapper<>(BuiltInRegistries.POINT_OF_INTEREST_TYPE);
    public static final IForgeRegistry<net.minecraft.world.entity.ai.memory.MemoryModuleType<?>> MEMORY_MODULE_TYPES = new RegistryWrapper<>(BuiltInRegistries.MEMORY_MODULE_TYPE);
    public static final IForgeRegistry<net.minecraft.world.entity.ai.sensing.SensorType<?>> SENSOR_TYPES = new RegistryWrapper<>(BuiltInRegistries.SENSOR_TYPE);
    public static final IForgeRegistry<net.minecraft.world.entity.schedule.Schedule> SCHEDULES = new RegistryWrapper<>(BuiltInRegistries.SCHEDULE);
    public static final IForgeRegistry<net.minecraft.world.entity.schedule.Activity> ACTIVITIES = new RegistryWrapper<>(BuiltInRegistries.ACTIVITY);
    public static final IForgeRegistry<net.minecraft.world.level.levelgen.carver.WorldCarver<?>> WORLD_CARVERS = new RegistryWrapper<>(BuiltInRegistries.CARVER);
    public static final IForgeRegistry<net.minecraft.world.level.levelgen.feature.Feature<?>> FEATURES = new RegistryWrapper<>(BuiltInRegistries.FEATURE);
    public static final IForgeRegistry<net.minecraft.world.level.chunk.status.ChunkStatus> CHUNK_STATUS = new RegistryWrapper<>(BuiltInRegistries.CHUNK_STATUS);
    public static final IForgeRegistry<net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProviderType<?>> BLOCK_STATE_PROVIDER_TYPES = new RegistryWrapper<>(BuiltInRegistries.BLOCKSTATE_PROVIDER_TYPE);
    public static final IForgeRegistry<net.minecraft.world.level.levelgen.feature.foliageplacers.FoliagePlacerType<?>> FOLIAGE_PLACER_TYPES = new RegistryWrapper<>(BuiltInRegistries.FOLIAGE_PLACER_TYPE);
    public static final IForgeRegistry<net.minecraft.world.level.levelgen.feature.treedecorators.TreeDecoratorType<?>> TREE_DECORATOR_TYPES = new RegistryWrapper<>(BuiltInRegistries.TREE_DECORATOR_TYPE);

    public static final class Keys {
        private Keys() {}

        public static final ResourceKey<? extends Registry<?>> BLOCKS = Registries.BLOCK;
        public static final ResourceKey<? extends Registry<?>> FLUIDS = Registries.FLUID;
        public static final ResourceKey<? extends Registry<?>> ITEMS = Registries.ITEM;
        public static final ResourceKey<? extends Registry<?>> MOB_EFFECTS = Registries.MOB_EFFECT;
        public static final ResourceKey<? extends Registry<?>> POTIONS = Registries.POTION;
        public static final ResourceKey<? extends Registry<?>> ATTRIBUTES = Registries.ATTRIBUTE;
        public static final ResourceKey<? extends Registry<?>> STAT_TYPES = Registries.STAT_TYPE;
        public static final ResourceKey<? extends Registry<?>> COMMAND_ARGUMENT_TYPES = Registries.COMMAND_ARGUMENT_TYPE;
        public static final ResourceKey<? extends Registry<?>> SOUND_EVENTS = Registries.SOUND_EVENT;
        public static final ResourceKey<? extends Registry<?>> ENTITY_TYPES = Registries.ENTITY_TYPE;
        public static final ResourceKey<? extends Registry<?>> PAINTING_VARIANTS = Registries.PAINTING_VARIANT;
        public static final ResourceKey<? extends Registry<?>> PARTICLE_TYPES = Registries.PARTICLE_TYPE;
        public static final ResourceKey<? extends Registry<?>> MENU_TYPES = Registries.MENU;
        public static final ResourceKey<? extends Registry<?>> BLOCK_ENTITY_TYPES = Registries.BLOCK_ENTITY_TYPE;
        public static final ResourceKey<? extends Registry<?>> RECIPE_TYPES = Registries.RECIPE_TYPE;
        public static final ResourceKey<? extends Registry<?>> RECIPE_SERIALIZERS = Registries.RECIPE_SERIALIZER;
        public static final ResourceKey<? extends Registry<?>> VILLAGER_PROFESSIONS = Registries.VILLAGER_PROFESSION;
        public static final ResourceKey<? extends Registry<?>> POI_TYPES = Registries.POINT_OF_INTEREST_TYPE;
        public static final ResourceKey<? extends Registry<?>> MEMORY_MODULE_TYPES = Registries.MEMORY_MODULE_TYPE;
        public static final ResourceKey<? extends Registry<?>> SENSOR_TYPES = Registries.SENSOR_TYPE;
        public static final ResourceKey<? extends Registry<?>> SCHEDULES = Registries.SCHEDULE;
        public static final ResourceKey<? extends Registry<?>> ACTIVITIES = Registries.ACTIVITY;
        public static final ResourceKey<? extends Registry<?>> WORLD_CARVERS = Registries.CARVER;
        public static final ResourceKey<? extends Registry<?>> FEATURES = Registries.FEATURE;
        public static final ResourceKey<? extends Registry<?>> CHUNK_STATUS = Registries.CHUNK_STATUS;
        public static final ResourceKey<? extends Registry<?>> BLOCK_STATE_PROVIDER_TYPES = Registries.BLOCK_STATE_PROVIDER_TYPE;
        public static final ResourceKey<? extends Registry<?>> FOLIAGE_PLACER_TYPES = Registries.FOLIAGE_PLACER_TYPE;
        public static final ResourceKey<? extends Registry<?>> TREE_DECORATOR_TYPES = Registries.TREE_DECORATOR_TYPE;
        public static final ResourceKey<? extends Registry<?>> BIOMES = Registries.BIOME;
        public static final ResourceKey<? extends Registry<?>> ENTITY_DATA_SERIALIZERS = NeoForgeRegistries.Keys.ENTITY_DATA_SERIALIZERS;
        public static final ResourceKey<? extends Registry<?>> GLOBAL_LOOT_MODIFIER_SERIALIZERS = NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS;
        public static final ResourceKey<? extends Registry<?>> BIOME_MODIFIER_SERIALIZERS = NeoForgeRegistries.Keys.BIOME_MODIFIER_SERIALIZERS;
        public static final ResourceKey<? extends Registry<?>> STRUCTURE_MODIFIER_SERIALIZERS = NeoForgeRegistries.Keys.STRUCTURE_MODIFIER_SERIALIZERS;
        public static final ResourceKey<? extends Registry<?>> FLUID_TYPES = NeoForgeRegistries.Keys.FLUID_TYPES;
        public static final ResourceKey<? extends Registry<?>> HOLDER_SET_TYPES = NeoForgeRegistries.Keys.HOLDER_SET_TYPES;
        public static final ResourceKey<? extends Registry<?>> BIOME_MODIFIERS = NeoForgeRegistries.Keys.BIOME_MODIFIERS;
        public static final ResourceKey<? extends Registry<?>> STRUCTURE_MODIFIERS = NeoForgeRegistries.Keys.STRUCTURE_MODIFIERS;
    }
}
