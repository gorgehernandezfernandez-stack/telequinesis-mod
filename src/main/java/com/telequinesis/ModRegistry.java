package com.telequinesis;

import com.telequinesis.entity.DebrisEntity;
import com.telequinesis.entity.SingularityEntity;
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
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Todo lo que el mod agrega al juego: objetos, entidades, sonidos y la pestaña creativa. */
public final class ModRegistry {
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, Telequinesis.ID);
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, Telequinesis.ID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(ForgeRegistries.MENU_TYPES, Telequinesis.ID);
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, Telequinesis.ID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Telequinesis.ID);

    public static final RegistryObject<Item> CORE = ITEMS.register("nucleo",
            () -> new CoreItem(new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC)));
    public static final RegistryObject<Item> SHARD = ITEMS.register("fragmento",
            () -> new ShardItem(new Item.Properties().stacksTo(16).rarity(Rarity.RARE)));

    public static final RegistryObject<EntityType<DebrisEntity>> DEBRIS = ENTITIES.register("escombro",
            () -> EntityType.Builder.<DebrisEntity>of(DebrisEntity::new, MobCategory.MISC)
                    .sized(0.9F, 0.9F).clientTrackingRange(10).updateInterval(1).fireImmune().build("escombro"));
    public static final RegistryObject<EntityType<SingularityEntity>> SINGULARITY = ENTITIES.register("singularidad",
            () -> EntityType.Builder.<SingularityEntity>of(SingularityEntity::new, MobCategory.MISC)
                    .sized(1.6F, 1.6F).clientTrackingRange(12).updateInterval(2).fireImmune().build("singularidad"));

    public static final RegistryObject<MenuType<PowerMenu>> POWER_MENU = MENUS.register("poderes",
            () -> IForgeMenuType.create((id, inventory, data) -> new PowerMenu(id, inventory)));

    public static final RegistryObject<SoundEvent> S_AWAKEN = sound("despertar");
    public static final RegistryObject<SoundEvent> S_SLEEP = sound("dormir");
    public static final RegistryObject<SoundEvent> S_GRAB = sound("agarre");
    public static final RegistryObject<SoundEvent> S_HOLD = sound("sostener");
    public static final RegistryObject<SoundEvent> S_THROW = sound("lanzar");
    public static final RegistryObject<SoundEvent> S_CRUSH = sound("comprimir");
    public static final RegistryObject<SoundEvent> S_PUSH = sound("empuje");
    public static final RegistryObject<SoundEvent> S_PULL = sound("atraccion");
    public static final RegistryObject<SoundEvent> S_SHIELD = sound("escudo");
    public static final RegistryObject<SoundEvent> S_SHIELD_HIT = sound("escudo_golpe");
    public static final RegistryObject<SoundEvent> S_RIP = sound("arrancar");
    public static final RegistryObject<SoundEvent> S_SLAM = sound("impacto");
    public static final RegistryObject<SoundEvent> S_LEVITATE = sound("gravedad");
    public static final RegistryObject<SoundEvent> S_SINGULARITY = sound("singularidad");
    public static final RegistryObject<SoundEvent> S_COLLAPSE = sound("colapso");
    public static final RegistryObject<SoundEvent> S_SENSE = sound("sentido");
    public static final RegistryObject<SoundEvent> S_BOOST = sound("turbo");
    public static final RegistryObject<SoundEvent> S_FLY = sound("vuelo");
    public static final RegistryObject<SoundEvent> S_PUNCH = sound("golpe");
    public static final RegistryObject<SoundEvent> S_HIT = sound("choque");
    public static final RegistryObject<SoundEvent> S_TICK = sound("seleccion");

    public static final RegistryObject<CreativeModeTab> TAB = TABS.register("telequinesis",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.telequinesis"))
                    .icon(() -> new ItemStack(CORE.get()))
                    .displayItems((params, output) -> {
                        output.accept(CORE.get());
                        output.accept(SHARD.get());
                    })
                    .build());

    private static final ResourceKey<DamageType> DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, Telequinesis.id("telequinesis"));

    private ModRegistry() {}

    private static RegistryObject<SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(Telequinesis.id(name)));
    }

    public static void register(IEventBus bus) {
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
