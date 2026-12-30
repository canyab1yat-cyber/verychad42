package com.example.orbital;

import com.example.orbital.net.Packets;
import com.example.orbital.server.StrikeManager;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.Rarity;

public class OrbitalMod implements ModInitializer {
    public static final String MOD_ID = "orbital_designator";

    public static final Item DESIGNATOR = new DesignatorItem(
            new Item.Settings().maxCount(1).rarity(Rarity.EPIC).fireproof());

    public static final Item ZEUS_PISTOL = new ZeusPistolItem(
            new Item.Settings().maxCount(1).rarity(Rarity.EPIC).fireproof());

    public static final SoundEvent ZEUS_SHOT = sound("zeus_shot");
    public static final SoundEvent ZEUS_ALARM = sound("zeus_alarm");
    public static final SoundEvent ZEUS_WAKE = sound("zeus_wake");
    public static final SoundEvent ZEUS_FLIGHT = sound("zeus_flight");
    public static final SoundEvent ZEUS_CHARGE = sound("zeus_charge");
    public static final SoundEvent ZEUS_STRIKE = sound("zeus_strike");

    public static final SoundEvent UFO_ARRIVE = sound("ufo_arrive");
    public static final SoundEvent CONSOLE_BEEP = sound("console_beep");
    public static final SoundEvent BUTTON_PRESS = sound("button_press");
    public static final SoundEvent ALARM = sound("alarm");
    public static final SoundEvent LASER_CHARGE = sound("laser_charge");
    public static final SoundEvent LASER_FIRE = sound("laser_fire");
    public static final SoundEvent BLAST = sound("blast");

    public static Identifier id(String path) {
        return Identifier.of(MOD_ID, path);
    }

    private static SoundEvent sound(String name) {
        Identifier id = id(name);
        return Registry.register(Registries.SOUND_EVENT, id, SoundEvent.of(id));
    }

    @Override
    public void onInitialize() {
        Registry.register(Registries.ITEM, id("designator"), DESIGNATOR);

        Registry.register(Registries.ITEM, id("zeus_call_pistol"), ZEUS_PISTOL);

        ItemGroup group = FabricItemGroup.builder()
                .icon(() -> new ItemStack(DESIGNATOR))
                .displayName(Text.translatable("itemGroup.orbital_designator"))
                .entries((context, entries) -> {
                    entries.add(DESIGNATOR);
                    entries.add(ZEUS_PISTOL);
                })
                .build();
        Registry.register(Registries.ITEM_GROUP, id("weapons"), group);

        Packets.register();
        StrikeManager.register();
    }
}
