package com.telequinesis;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Objeto, apartado del inventario y sonidos. */
public final class ModStuff {
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, Telequinesis.ID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Telequinesis.ID);
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, Telequinesis.ID);

    public static final RegistryObject<Item> ORB = ITEMS.register("orbe", () -> new OrbItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE).fireResistant()));
    public static final RegistryObject<CreativeModeTab> TAB = TABS.register("poderes", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.telequinesis"))
            .icon(() -> new ItemStack(ORB.get()))
            .displayItems((params, out) -> out.accept(ORB.get()))
            .build());

    public static final RegistryObject<SoundEvent>
            GRAB = sound("agarre"), HOLD = sound("sostener"), STRAIN = sound("esfuerzo"), PRESS = sound("presion"),
            THROW = sound("lanzar"), FLY = sound("vuelo"), CRASH = sound("choque"), IMPACT = sound("impacto"), THUD = sound("golpe"),
            TEAR = sound("arrancar"), BONE = sound("hueso"), FLESH = sound("carne"), SPLASH = sound("salpicar"),
            PUSH = sound("empuje"), BOOM = sound("estampido"), TICK = sound("seleccion"), WAKE = sound("despertar"), SLEEP = sound("dormir");

    private ModStuff() {}

    private static RegistryObject<SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(Telequinesis.ID, name)));
    }
    static void register(IEventBus bus) {
        ITEMS.register(bus);
        TABS.register(bus);
        SOUNDS.register(bus);
    }
}
