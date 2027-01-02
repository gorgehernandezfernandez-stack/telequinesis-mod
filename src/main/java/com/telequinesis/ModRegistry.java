package com.telequinesis;

import com.telequinesis.block.PlateBlock;
import com.telequinesis.entity.ClodEntity;
import com.telequinesis.entity.DebrisEntity;
import com.telequinesis.item.CoreItem;
import com.telequinesis.item.ShardItem;
import com.telequinesis.menu.PowerMenu;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Todo lo que el mod agrega al juego: objetos, entidades, sonidos y la pestaña creativa. */
public final class ModRegistry {
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, Telequinesis.ID);
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, Telequinesis.ID);
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, Telequinesis.ID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(ForgeRegistries.MENU_TYPES, Telequinesis.ID);
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, Telequinesis.ID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Telequinesis.ID);

    public static final RegistryObject<Item> CORE = ITEMS.register("nucleo",
            () -> new CoreItem(new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC), false));
    /** El magnetismo es otro poder, con su propio núcleo. */
    public static final RegistryObject<Item> MAGNET_CORE = ITEMS.register("nucleo_magnetico",
            () -> new CoreItem(new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC), true));
    public static final RegistryObject<Item> SHARD = ITEMS.register("fragmento",
            () -> new ShardItem(new Item.Properties().stacksTo(16).rarity(Rarity.RARE)));

    /** El muro de hierro. Sin objeto y sin botín: no hay forma de juntar hierro con él. */
    public static final RegistryObject<Block> PLATE = BLOCKS.register("placa",
            () -> new PlateBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(30f, 1200f).sound(SoundType.METAL).noLootTable().pushReaction(PushReaction.BLOCK)));

    public static final RegistryObject<EntityType<DebrisEntity>> DEBRIS = ENTITIES.register("escombro",
            () -> EntityType.Builder.<DebrisEntity>of(DebrisEntity::new, MobCategory.MISC)
                    .sized(0.9F, 0.9F).clientTrackingRange(10).updateInterval(1).fireImmune().build("escombro"));

    public static final RegistryObject<EntityType<ClodEntity>> CLOD = ENTITIES.register("terron",
            () -> EntityType.Builder.<ClodEntity>of(ClodEntity::new, MobCategory.MISC)
                    .sized(1F, 1F).clientTrackingRange(10).updateInterval(1).fireImmune().noSave().build("terron"));

    public static final RegistryObject<MenuType<PowerMenu>> POWER_MENU = MENUS.register("poderes",
            () -> IForgeMenuType.create((id, inventory, data) -> new PowerMenu(id, inventory, data.readBoolean())));

    public static final RegistryObject<SoundEvent> S_AWAKEN = sound("despertar");
    public static final RegistryObject<SoundEvent> S_SLEEP = sound("dormir");
    public static final RegistryObject<SoundEvent> S_GRAB = sound("agarre");
    public static final RegistryObject<SoundEvent> S_HOLD = sound("sostener");
    public static final RegistryObject<SoundEvent> S_HOLD_STRAIN = sound("esfuerzo");
    public static final RegistryObject<SoundEvent> S_THROW = sound("lanzar");
    public static final RegistryObject<SoundEvent> S_PUSH = sound("empuje");
    public static final RegistryObject<SoundEvent> S_SHIELD_HIT = sound("rebote");
    public static final RegistryObject<SoundEvent> S_RIP = sound("arrancar");
    public static final RegistryObject<SoundEvent> S_SLAM = sound("impacto");
    public static final RegistryObject<SoundEvent> S_FLY = sound("vuelo");
    public static final RegistryObject<SoundEvent> S_TAKEOFF = sound("despegue");
    public static final RegistryObject<SoundEvent> S_BOOM = sound("estampido");
    public static final RegistryObject<SoundEvent> S_PUNCH = sound("golpe");
    public static final RegistryObject<SoundEvent> S_HIT = sound("choque");
    public static final RegistryObject<SoundEvent> S_FLESH = sound("carne");
    public static final RegistryObject<SoundEvent> S_BONE = sound("hueso");
    public static final RegistryObject<SoundEvent> S_BURST = sound("reventar");
    public static final RegistryObject<SoundEvent> S_SPLAT = sound("salpicar");
    public static final RegistryObject<SoundEvent> S_PRESSURE = sound("presion");
    public static final RegistryObject<SoundEvent> S_HEARTBEAT = sound("corazon");
    public static final RegistryObject<SoundEvent> S_BLADE = sound("filo");
    public static final RegistryObject<SoundEvent> S_BLENDER = sound("licuadora");
    /** Metal: raspa al salir del suelo, zumba, silba, se clava, suena a golpe, se dobla, se junta, cae y revienta. */
    public static final RegistryObject<SoundEvent> S_SCRAPE = sound("metal_sale");
    public static final RegistryObject<SoundEvent> S_RING = sound("metal_canta");
    public static final RegistryObject<SoundEvent> S_WHOOSH = sound("metal_silba");
    public static final RegistryObject<SoundEvent> S_STICK = sound("metal_clava");
    public static final RegistryObject<SoundEvent> S_CLANG = sound("metal_golpe");
    public static final RegistryObject<SoundEvent> S_BEND = sound("metal_cruje");
    public static final RegistryObject<SoundEvent> S_PLATE = sound("metal_lamina");
    public static final RegistryObject<SoundEvent> S_GATHER = sound("metal_junta");
    public static final RegistryObject<SoundEvent> S_MAGNET = sound("iman");
    public static final RegistryObject<SoundEvent> S_FALL = sound("meteoro");
    public static final RegistryObject<SoundEvent> S_CRASH = sound("meteoro_cae");
    public static final RegistryObject<SoundEvent> S_EQUIP = sound("equipar");
    public static final RegistryObject<SoundEvent> S_TICK = sound("seleccion");

    public static final RegistryObject<CreativeModeTab> TAB = TABS.register("telequinesis",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.telequinesis"))
                    .icon(() -> new ItemStack(CORE.get()))
                    .displayItems((params, output) -> {
                        output.accept(CORE.get());
                        output.accept(MAGNET_CORE.get());
                        output.accept(SHARD.get());
                    })
                    .build());

    private static final ResourceKey<DamageType> DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, Telequinesis.id("telequinesis"));

    private ModRegistry() {}

    /** El núcleo de cada poder. */
    public static Item core(boolean metal) {
        return (metal ? MAGNET_CORE : CORE).get();
    }

    private static RegistryObject<SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(Telequinesis.id(name)));
    }

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        ENTITIES.register(bus);
        MENUS.register(bus);
        SOUNDS.register(bus);
        TABS.register(bus);
    }

    /** Daño telequinético; si lo causó un jugador, la baja cuenta como suya. */
    public static DamageSource damage(Level level, Entity direct, Entity owner) {
        return new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(DAMAGE), direct, owner);
    }
}
