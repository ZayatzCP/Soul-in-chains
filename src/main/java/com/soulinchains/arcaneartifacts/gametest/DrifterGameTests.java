package com.soulinchains.arcaneartifacts.gametest;

import com.soulinchains.arcaneartifacts.ArcaneArtifacts;
import com.soulinchains.arcaneartifacts.astral.Drifter;
import com.soulinchains.arcaneartifacts.astral.DrifterChunk;
import com.soulinchains.arcaneartifacts.astral.DrifterTricks;
import com.soulinchains.arcaneartifacts.astral.DrifterTricks.Trick;
import com.soulinchains.arcaneartifacts.registry.ModItems;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import com.soulinchains.arcaneartifacts.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Drifter (1.48): it gathers, it gives everything back when it falls, it slams, it hurls, it strikes hard. */
@GameTestHolder(ArcaneArtifacts.MODID)
@PrefixGameTestTemplate(false)
public final class DrifterGameTests {
    private static final String ARENA = "arena";

    private DrifterGameTests() {
    }

    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void theDrifterGathersAndGivesItBack(GameTestHelper helper) {
        Drifter drifter = helper.spawnWithNoFreeWill(ModEntities.DRIFTER.get(), new BlockPos(4, 2, 4));
        helper.assertTrue(drifter.getTarget() == null, "It starts no fight");
        ItemEntity lying = new ItemEntity(helper.getLevel(), drifter.getX() + 1, drifter.getY(), drifter.getZ(), new ItemStack(Items.DIAMOND_PICKAXE));
        lying.setNoPickUpDelay();
        helper.getLevel().addFreshEntity(lying);
        helper.assertTrue(drifter.gather() == 1 && lying.isRemoved(), "It takes what lies about");
        helper.assertTrue(drifter.pack().stream().anyMatch(s -> s.is(Items.DIAMOND_PICKAXE)), "Into its pack");
        ItemStack rest = drifter.stow(new ItemStack(Items.COBBLESTONE, 64));
        helper.assertTrue(rest.isEmpty(), "There is room in the pack");
        drifter.kill();
        helper.runAfterDelay(3, () -> {
            AABB around = drifter.getBoundingBox().inflate(6);
            boolean pick = !helper.getLevel().getEntitiesOfClass(ItemEntity.class, around, e -> e.getItem().is(Items.DIAMOND_PICKAXE)).isEmpty();
            helper.assertTrue(pick, "When it falls, its pack spills out");
            helper.assertTrue(drifter.pack().stream().allMatch(ItemStack::isEmpty), "And the pack is empty");
            helper.succeed();
        });
    }

    @GameTest(template = ARENA)
    public static void theDrifterSlamsAndStrikes(GameTestHelper helper) {
        Drifter drifter = helper.spawnWithNoFreeWill(ModEntities.DRIFTER.get(), new BlockPos(4, 2, 4));
        Cow near = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(6, 2, 4));
        Cow far = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(4, 2, 4).offset(0, 0, 0));
        far.moveTo(drifter.getX() + 12, drifter.getY(), drifter.getZ());
        helper.assertTrue(drifter.slam() >= 1, "The slam strikes what stands near");
        helper.assertTrue(near.getHealth() < near.getMaxHealth() && near.getDeltaMovement().y > 0.5, "Hurt and thrown up");
        helper.assertTrue(far.getHealth() == far.getMaxHealth(), "But not what stands far");
        Cow struck = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(5, 2, 6));
        helper.assertTrue(drifter.doHurtTarget(struck), "Its blow lands");
        helper.assertTrue(struck.getDeltaMovement().y > 0.4, "And throws one off one's feet");
        helper.succeed();
    }

    @GameTest(template = ARENA)
    public static void theDrifterHurlsWhatItCarries(GameTestHelper helper) {
        Drifter drifter = helper.spawnWithNoFreeWill(ModEntities.DRIFTER.get(), new BlockPos(2, 2, 2));
        Cow cow = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(7, 2, 7));
        drifter.stow(new ItemStack(Items.OBSIDIAN, 64));
        DrifterChunk chunk = drifter.hurl(cow);
        helper.assertTrue(chunk.isAlive() && chunk.getOwner() == drifter, "A block flies");
        helper.assertTrue(chunk.getDeltaMovement().length() > 1, "Fast");
        helper.assertTrue(chunk.block().is(Blocks.OBSIDIAN) || chunk.block().is(Blocks.SNOW_BLOCK) || chunk.block().is(Blocks.GRAY_CONCRETE),
                "Out of its pack or the Abyss's snow: " + chunk.block());
        chunk.discard();
        helper.succeed();
    }

    @GameTest(template = ARENA)
    public static void theDrifterComesWithAStuffedPack(GameTestHelper helper) {
        Drifter drifter = helper.spawnWithNoFreeWill(ModEntities.DRIFTER.get(), new BlockPos(4, 2, 4));
        drifter.stockUp();
        long mine = drifter.pack().stream().filter(st -> !st.isEmpty()
                && net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(st.getItem()).getNamespace().equals(ArcaneArtifacts.MODID)).count();
        helper.assertTrue(mine >= 10, "Mostly the mod's things and goods: " + mine);
        helper.assertTrue(drifter.pack().stream().noneMatch(st -> st.getItem() instanceof net.minecraft.world.item.SpawnEggItem), "No spawn eggs");
        long before = drifter.pack().stream().filter(st -> !st.isEmpty()).count();
        drifter.stockUp();
        helper.assertTrue(drifter.pack().stream().filter(st -> !st.isEmpty()).count() == before, "It stocks up only once");
        helper.succeed();
    }

    @GameTest(template = ARENA)
    public static void everyThingHasItsTrick(GameTestHelper helper) {
        helper.assertTrue(DrifterTricks.trickFor(new ItemStack(Items.GOLDEN_APPLE)) == Trick.EAT, "Food is eaten");
        helper.assertTrue(DrifterTricks.trickFor(PotionContents.createItemStack(Items.POTION, Potions.HEALING)) == Trick.DRINK, "Good potions drunk");
        helper.assertTrue(DrifterTricks.trickFor(PotionContents.createItemStack(Items.POTION, Potions.HARMING)) == Trick.SPLASH, "Bad ones thrown");
        helper.assertTrue(DrifterTricks.trickFor(new ItemStack(Items.IRON_SWORD)) == Trick.WIELD, "Weapons wielded");
        helper.assertTrue(DrifterTricks.trickFor(new ItemStack(ModItems.MIRROR_SHIELD.get())) == Trick.SHIELD, "Shields raised");
        helper.assertTrue(DrifterTricks.trickFor(new ItemStack(Items.COBBLESTONE)) == Trick.HURL, "Blocks hurled");
        helper.assertTrue(DrifterTricks.trickFor(new ItemStack(Items.ENDER_PEARL)) == Trick.BLINK, "Pearls blink");
        helper.assertTrue(DrifterTricks.trickFor(new ItemStack(ModItems.REVOLVER.get())) == Trick.GUNSHOT, "Guns fire");
        helper.assertTrue(DrifterTricks.trickFor(new ItemStack(ModItems.SOUL_LANTERN.get())) == Trick.SOULS, "Lanterns let souls out");
        helper.assertTrue(DrifterTricks.trickFor(new ItemStack(ModItems.CHAIN_SICKLE.get())) == Trick.CHAINS, "Chains bind");
        helper.assertTrue(DrifterTricks.trickFor(new ItemStack(ModItems.BOTTLE_OF_SOURCE.get())) == Trick.MEND, "Source mends");
        helper.assertTrue(DrifterTricks.trickFor(new ItemStack(ModItems.FLYING_BROOM.get())) == Trick.LEAP, "A broom flies");
        helper.assertTrue(DrifterTricks.trickFor(new ItemStack(ModItems.HEART_CHARM.get())) == Trick.TRINKET, "Trinkets are worn");
        helper.assertTrue(DrifterTricks.trickFor(new ItemStack(Items.IRON_INGOT)) == null, "Plain goods are no use in a fight");
        int tricked = 0;
        for (var item : DrifterTricks.modGoods()) {
            if (DrifterTricks.trickFor(new ItemStack(item)) != null) {
                tricked++;
            }
        }
        helper.assertTrue(tricked >= DrifterTricks.modGoods().size() / 2, "Most things of the mod do something: " + tricked);
        helper.succeed();
    }

    @GameTest(template = ARENA)
    public static void theDrifterUsesWhatItPullsOut(GameTestHelper helper) {
        Drifter drifter = helper.spawnWithNoFreeWill(ModEntities.DRIFTER.get(), new BlockPos(2, 2, 2));
        Cow cow = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(7, 2, 7));
        drifter.setHealth(100F);
        ItemStack apple = new ItemStack(Items.GOLDEN_APPLE, 2);
        helper.assertTrue(DrifterTricks.perform(drifter, apple, cow) == Trick.EAT && drifter.getHealth() > 100F && apple.getCount() == 1,
                "It eats and heals: " + drifter.getHealth());
        double fist = drifter.getAttributeValue(Attributes.ATTACK_DAMAGE);
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        DrifterTricks.perform(drifter, sword, cow);
        helper.assertTrue(drifter.getItemBySlot(EquipmentSlot.MAINHAND).is(Items.DIAMOND_SWORD) && !sword.isEmpty(), "It wields the sword and keeps it");
        helper.assertTrue(drifter.getOffhandItem().is(Items.DIAMOND_SWORD), "And shows what it pulled out");
        DrifterTricks.perform(drifter, new ItemStack(ModItems.CHAIN_SICKLE.get()), cow);
        helper.assertTrue(cow.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "Chains bind the target");
        Drifter bare = helper.spawnWithNoFreeWill(ModEntities.DRIFTER.get(), new BlockPos(6, 2, 2));
        bare.setHealth(100F);
        drifter.removeAllEffects();
        drifter.setAbsorptionAmount(0F);
        float hp = drifter.getHealth();
        DrifterTricks.perform(drifter, new ItemStack(ModItems.MIRROR_SHIELD.get()), cow);
        drifter.hurt(helper.getLevel().damageSources().generic(), 10F);
        bare.hurt(helper.getLevel().damageSources().generic(), 10F);
        float shieldedLoss = hp - drifter.getHealth();
        float bareLoss = 100F - bare.getHealth();
        helper.assertTrue(drifter.shielded() && Math.abs(shieldedLoss - bareLoss * Drifter.SHIELDED) < 0.3F,
                "A raised shield takes most of a blow: " + shieldedLoss + " of " + bareLoss);
        drifter.stow(new ItemStack(Items.COOKED_BEEF, 3));
        drifter.setHealth(50F);
        helper.assertTrue(drifter.rummage(cow) == Trick.EAT, "Badly hurt, it reaches for food first");
        helper.runAfterDelay(3, () -> {
            helper.assertTrue(drifter.getAttributeValue(Attributes.ATTACK_DAMAGE) > fist, "The sword makes its blows harder");
            helper.succeed();
        });
    }
}
