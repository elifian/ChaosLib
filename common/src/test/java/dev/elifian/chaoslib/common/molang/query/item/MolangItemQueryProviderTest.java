package dev.elifian.chaoslib.common.molang.query.item;

import dev.elifian.chaoslib.common.molang.MolangQueryNames;
import dev.elifian.chaoslib.common.molang.MolangRuntime;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class MolangItemQueryProviderTest {
    private static final double EPSILON = 1.0e-9d;

    @Test
    void useDurationsInSeconds() {
        MolangItemQueryProvider provider = provider(true, InteractionHand.MAIN_HAND);

        assertEquals(3.0d, provider.getQueryValue(MolangQueryNames.ITEM_MAX_USE_DURATION).asNumber(), EPSILON);
        assertEquals(2.5d, provider.getQueryValue(MolangQueryNames.ITEM_IN_USE_DURATION).asNumber(), EPSILON);
        assertEquals(0.5d, provider.getQueryValue(MolangQueryNames.ITEM_REMAINING_USE_DURATION).asNumber(), EPSILON);
        assertEquals(2.0d, provider.getQueryValue(MolangQueryNames.MAIN_HAND_ITEM_MAX_DURATION).asNumber(), EPSILON);
        assertEquals(2.5d, provider.getQueryValue(MolangQueryNames.MAIN_HAND_ITEM_USE_DURATION).asNumber(), EPSILON);
    }

    @Test
    void offHandUseIsNotMainHand() {
        MolangItemQueryProvider provider = provider(true, InteractionHand.OFF_HAND);

        assertEquals(2.5d, provider.getQueryValue(MolangQueryNames.ITEM_IN_USE_DURATION).asNumber(), EPSILON);
        assertEquals(0.0d, provider.getQueryValue(MolangQueryNames.MAIN_HAND_ITEM_USE_DURATION).asNumber(), EPSILON);
    }

    @Test
    void idleHasNoUseDuration() {
        MolangItemQueryProvider provider = provider(false, InteractionHand.MAIN_HAND);

        assertEquals(0.0d, provider.getQueryValue(MolangQueryNames.ITEM_IN_USE_DURATION).asNumber(), EPSILON);
        assertEquals(0.0d, provider.getQueryValue(MolangQueryNames.ITEM_REMAINING_USE_DURATION).asNumber(), EPSILON);
    }

    @Test
    void durability() {
        MolangItemQueryProvider provider = provider(false, InteractionHand.MAIN_HAND);

        assertEquals(100.0d, provider.getQueryValue(MolangQueryNames.MAX_DURABILITY).asNumber(), EPSILON);
        assertEquals(70.0d, provider.getQueryValue(MolangQueryNames.REMAINING_DURABILITY).asNumber(), EPSILON);
    }

    @Test
    void armorSlots() {
        MolangItemQueryProvider provider = provider(false, InteractionHand.MAIN_HAND);

        assertEquals(1.0d, provider.callQuery(MolangQueryNames.HAS_ARMOR_SLOT, List.of(number(0))).asNumber(), EPSILON);
        assertEquals(0.0d, provider.callQuery(MolangQueryNames.HAS_ARMOR_SLOT, List.of(number(1))).asNumber(), EPSILON);
        assertEquals("leather", provider.callQuery(MolangQueryNames.ARMOR_MATERIAL_SLOT, List.of(number(0))).asString());
        assertEquals(1.0d, provider.getQueryValue(MolangQueryNames.EQUIPMENT_COUNT).asNumber(), EPSILON);
    }

    @Test
    void slotBoneNames() {
        MolangItemQueryProvider provider = provider(false, InteractionHand.MAIN_HAND);

        assertEquals("off_hand", provider.callQuery(MolangQueryNames.ITEM_SLOT_TO_BONE_NAME, List.of(number(1))).asString());
        assertEquals("head", provider.callQuery(MolangQueryNames.ITEM_SLOT_TO_BONE_NAME, List.of(number(2))).asString());
        assertEquals("feet", provider.callQuery(MolangQueryNames.ITEM_SLOT_TO_BONE_NAME, List.of(number(5))).asString());
        assertEquals("main_hand", provider.callQuery(MolangQueryNames.ITEM_SLOT_TO_BONE_NAME, List.of(number(9))).asString());
    }

    private static MolangItemQueryProvider provider(boolean using, InteractionHand hand) {
        MolangItemQueryProvider.StackAccess mainHand = stack(false, 40, 100, 30, null);
        MolangItemQueryProvider.StackAccess active = stack(false, 60, 0, 0, null);
        MolangItemQueryProvider.StackAccess helmet = stack(false, 0, 0, 0, "leather");
        MolangItemQueryProvider.StackAccess empty = stack(true, 0, 0, 0, null);

        return new MolangItemQueryProvider(new MolangItemQueryProvider.Access() {
            @Override
            public MolangItemQueryProvider.StackAccess getMainHandStack() {
                return mainHand;
            }

            @Override
            public MolangItemQueryProvider.StackAccess getOffHandStack() {
                return empty;
            }

            @Override
            public MolangItemQueryProvider.StackAccess getActiveItem() {
                return active;
            }

            @Override
            public boolean isUsingItem() {
                return using;
            }

            @Override
            public InteractionHand getActiveHand() {
                return hand;
            }

            @Override
            public int getItemUseTimeLeft() {
                return 10;
            }

            @Override
            public MolangItemQueryProvider.StackAccess getEquippedStack(EquipmentSlot slot) {
                return slot == EquipmentSlot.HEAD ? helmet : empty;
            }

            @Override
            public boolean isCoolingDown(MolangItemQueryProvider.StackAccess stack) {
                return false;
            }
        });
    }

    private static MolangItemQueryProvider.StackAccess stack(boolean empty, int maxUseTime, int maxDamage, int damage, String armorMaterial) {
        return new MolangItemQueryProvider.StackAccess() {
            @Override
            public boolean isEmpty() {
                return empty;
            }

            @Override
            public int getMaxUseTime() {
                return maxUseTime;
            }

            @Override
            public int getMaxDamage() {
                return maxDamage;
            }

            @Override
            public int getDamage() {
                return damage;
            }

            @Override
            public boolean isDamageable() {
                return maxDamage > 0;
            }

            @Override
            public boolean isUsedOnRelease() {
                return false;
            }

            @Override
            public boolean hasItemTag(String tagName) {
                return false;
            }

            @Override
            public String getItemId() {
                return null;
            }

            @Override
            public String getArmorMaterialName() {
                return armorMaterial;
            }
        };
    }

    private static MolangRuntime.MolangValue number(double value) {
        return MolangRuntime.MolangValue.number(value);
    }
}
