package sokol;

import java.util.*;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.item.*;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.recipe.Ingredient;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.*;
import net.minecraft.util.math.*;
import net.minecraft.world.RaycastContext;

public class Sokol implements ModInitializer {
    static Item helmet, full, arms, torso, legs, boots;
    static final Map<UUID, Integer> energy = new HashMap<>();
    static final Map<UUID, Integer> cooldown = new HashMap<>();
    static final Set<UUID> flyers = new HashSet<>();

    static RegistryEntry<ArmorMaterial> material(String name) {
        Map<ArmorItem.Type, Integer> def = Map.of(ArmorItem.Type.HELMET, 3, ArmorItem.Type.CHESTPLATE, 8,
                ArmorItem.Type.LEGGINGS, 6, ArmorItem.Type.BOOTS, 3);
        return Registry.registerReference(Registries.ARMOR_MATERIAL, Identifier.of("sokol", name),
                new ArmorMaterial(def, 15, SoundEvents.ITEM_ARMOR_EQUIP_NETHERITE, () -> Ingredient.ofItems(Items.IRON_INGOT),
                        List.of(new ArmorMaterial.Layer(Identifier.of("sokol", name))), 3f, 0.1f));
    }

    static Item item(String id, RegistryEntry<ArmorMaterial> m, ArmorItem.Type type) {
        return Registry.register(Registries.ITEM, Identifier.of("sokol", id),
                new ArmorItem(m, type, new Item.Settings().maxDamage(type.getMaxDamage(40))));
    }

    public void onInitialize() {
        RegistryEntry<ArmorMaterial> base = material("sokol");
        helmet = item("helmet", base, ArmorItem.Type.HELMET);
        full = item("chest", base, ArmorItem.Type.CHESTPLATE);
        arms = item("arms", material("arms"), ArmorItem.Type.CHESTPLATE);
        torso = item("torso", material("torso"), ArmorItem.Type.CHESTPLATE);
        legs = item("legs", base, ArmorItem.Type.LEGGINGS);
        boots = item("boots", base, ArmorItem.Type.BOOTS);

        PayloadTypeRegistry.playC2S().register(ActionPayload.ID, ActionPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(EnergyPayload.ID, EnergyPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ActionPayload.ID, (p, ctx) -> act(ctx.player(), p.action()));
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayerEntity pl : server.getPlayerManager().getPlayerList()) tick(pl);
        });
    }

    static boolean ours(ItemStack s) {
        Item i = s.getItem();
        return i == helmet || i == full || i == arms || i == torso || i == legs || i == boots;
    }

    static void equip(ServerPlayerEntity p, EquipmentSlot slot, Item item) {
        ItemStack old = p.getEquippedStack(slot);
        if (old.isOf(item)) return;
        if (!old.isEmpty() && !ours(old)) p.getInventory().offerOrDrop(old.copy());
        p.equipStack(slot, new ItemStack(item));
        ServerWorld w = p.getServerWorld();
        double y = p.getY() + (slot == EquipmentSlot.FEET ? 0.2 : slot == EquipmentSlot.LEGS ? 0.7 : slot == EquipmentSlot.CHEST ? 1.2 : 1.7);
        for (int i = 20; i >= 0; i--) {
            double d = i * 0.2;
            w.spawnParticles(ParticleTypes.END_ROD, p.getX() + d, y + d * 0.4, p.getZ() + d, 2, 0.05, 0.05, 0.05, 0);
        }
        w.playSound(null, p.getX(), y, p.getZ(), SoundEvents.BLOCK_BEACON_ACTIVATE, SoundCategory.PLAYERS, 0.7f, 1.8f);
    }

    static void act(ServerPlayerEntity p, int a) {
        ItemStack chest = p.getEquippedStack(EquipmentSlot.CHEST);
        boolean hasArms = chest.isOf(arms) || chest.isOf(full);
        boolean hasTorso = chest.isOf(torso) || chest.isOf(full);
        switch (a) {
            case 0 -> equip(p, EquipmentSlot.CHEST, hasTorso ? full : arms);
            case 1 -> { equip(p, EquipmentSlot.LEGS, legs); equip(p, EquipmentSlot.FEET, boots); }
            case 2 -> equip(p, EquipmentSlot.CHEST, hasArms ? full : torso);
            case 3 -> {
                equip(p, EquipmentSlot.HEAD, helmet); equip(p, EquipmentSlot.CHEST, full);
                equip(p, EquipmentSlot.LEGS, legs); equip(p, EquipmentSlot.FEET, boots);
            }
            case 4 -> {
                for (EquipmentSlot s : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET})
                    if (ours(p.getEquippedStack(s))) p.equipStack(s, ItemStack.EMPTY);
            }
            case 5 -> { if (hasArms) blast(p); }
            case 6 -> {
                if (p.getAbilities().allowFlying) {
                    p.getAbilities().flying = !p.getAbilities().flying;
                    p.sendAbilitiesUpdate();
                }
            }
        }
    }

    static void blast(ServerPlayerEntity p) {
        UUID id = p.getUuid();
        int e = energy.getOrDefault(id, 100);
        if (e < 10 || cooldown.getOrDefault(id, 0) > 0) return;
        energy.put(id, e - 10);
        cooldown.put(id, 10);
        ServerWorld w = p.getServerWorld();
        Vec3d start = p.getEyePos(), dir = p.getRotationVec(1f);
        Vec3d end = w.raycast(new RaycastContext(start, start.add(dir.multiply(40)), RaycastContext.ShapeType.COLLIDER,
                RaycastContext.FluidHandling.NONE, p)).getPos();
        EntityHitResult hit = ProjectileUtil.raycast(p, start, end, new Box(start, end).expand(1),
                t -> t instanceof LivingEntity && t.isAlive(), start.squaredDistanceTo(end));
        if (hit != null) {
            hit.getEntity().damage(w.getDamageSources().playerAttack(p), 12f);
            end = hit.getPos();
        }
        for (double d = 1; d < start.distanceTo(end); d += 0.5) {
            Vec3d v = start.add(dir.multiply(d));
            w.spawnParticles(ParticleTypes.END_ROD, v.x, v.y - 0.3, v.z, 1, 0, 0, 0, 0);
        }
        w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ENTITY_FIREWORK_ROCKET_BLAST, SoundCategory.PLAYERS, 1f, 1.4f);
    }

    static void tick(ServerPlayerEntity p) {
        UUID id = p.getUuid();
        int e = energy.getOrDefault(id, 100);
        cooldown.computeIfPresent(id, (k, v) -> v > 0 ? v - 1 : 0);
        boolean free = p.isCreative() || p.isSpectator();
        boolean canFly = p.getEquippedStack(EquipmentSlot.FEET).isOf(boots) && e > 0;
        var ab = p.getAbilities();
        if (canFly) {
            flyers.add(id);
            if (!ab.allowFlying) { ab.allowFlying = true; p.sendAbilitiesUpdate(); }
        } else if (flyers.remove(id) && !free) {
            ab.allowFlying = false; ab.flying = false; p.sendAbilitiesUpdate();
            p.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOW_FALLING, 200));
        }
        if (canFly && ab.flying) {
            p.getServerWorld().spawnParticles(ParticleTypes.FLAME, p.getX(), p.getY(), p.getZ(), 3, 0.1, 0, 0.1, 0.01);
            if (!free && p.age % 20 == 0) e -= 1;
        } else if (p.age % 10 == 0) e += 1;
        e = Math.max(0, Math.min(100, e));
        energy.put(id, e);
        if (p.age % 5 == 0 && ServerPlayNetworking.canSend(p, EnergyPayload.ID)) ServerPlayNetworking.send(p, new EnergyPayload(e));
    }
}
