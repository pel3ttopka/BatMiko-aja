
package pl.da4k.batmikolaja;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.passive.DonkeyEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.text.Style;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.entity.player.PlayerEntity;

import java.util.Map;
import java.util.UUID;
import java.util.Iterator;
import java.util.Set;
import java.util.HashMap;
import java.util.HashSet;

public class BatMikolaja implements ModInitializer {
    public static final String MOD_ID = "batmikolaja";

    public static final Item BAT_MIKOLAJA = Registry.register(
            Registries.ITEM,
            Identifier.of(MOD_ID, "bat_mikolaja"),
            new SantaFeatherItem(new Item.Settings().maxCount(1))
    );

    private static final Map<UUID, ReindeerRun> RUNNING = new HashMap<>();

    @Override
    public void onInitialize() {
        ServerTickEvents.END_WORLD_TICK.register(BatMikolaja::tickReindeer);
    }

    private static void tickReindeer(ServerWorld world) {
        Iterator<Map.Entry<UUID, ReindeerRun>> iterator = RUNNING.entrySet().iterator();

        while (iterator.hasNext()) {
            Map.Entry<UUID, ReindeerRun> entry = iterator.next();
            ReindeerRun run = entry.getValue();
            Entity entity = world.getEntity(entry.getKey());

            if (!(entity instanceof DonkeyEntity donkey)
                    || !donkey.isAlive()
                    || run.ticksLeft-- <= 0) {
                if (entity != null) {
                    entity.discard();
                }
                iterator.remove();
                continue;
            }

            donkey.setVelocity(
                    run.direction.x * 1.15,
                    donkey.getVelocity().y,
                    run.direction.z * 1.15
            );

            donkey.velocityModified = true;

            donkey.setYaw((float) (
                    Math.atan2(-run.direction.x, run.direction.z)
                            * 180.0 / Math.PI
            ));

            Box area = donkey.getBoundingBox().expand(1.15);

            for (LivingEntity target : world.getEntitiesByClass(
                    LivingEntity.class,
                    area,
                    candidate -> candidate.isAlive()
                            && !candidate.getUuid().equals(run.owner)
                            && !run.hit.contains(candidate.getUuid())
                            && !(candidate instanceof DonkeyEntity)
            )) {
                target.damage(
                        world,
                        world.getDamageSources().mobAttack(donkey),
                        6.0F
                );

                run.hit.add(target.getUuid());
            }
        }
    }

    private static class ReindeerRun {
        final UUID owner;
        final Vec3d direction;
        final Set<UUID> hit = new HashSet<>();
        int ticksLeft = 100;

        ReindeerRun(UUID owner, Vec3d direction) {
            this.owner = owner;
            this.direction = direction;
        }
    }

    private static class SantaFeatherItem extends Item {
        SantaFeatherItem(Settings settings) {
            super(settings);
        }

        @Override
        public Text getName(ItemStack stack) {
            return Text.literal("Bat Mikołaja")
                    .setStyle(
                            Style.EMPTY
                                    .withBold(true)
                                    .withColor(0x4B2E19)
                    );
        }

        @Override
        public ActionResult use(
                World world,
                PlayerEntity user,
                Hand hand
        ) {
            ItemStack stack = user.getStackInHand(hand);

            if (user.getItemCooldownManager().isCoolingDown(stack)) {
                return ActionResult.FAIL;
            }

            if (!world.isClient && world instanceof ServerWorld serverWorld) {
                Vec3d direction = user.getRotationVec(1.0F).normalize();

                for (int i = 0; i < 3; i++) {
                    Vec3d side = new Vec3d(
                            -direction.z,
                            0,
                            direction.x
                    ).multiply((i - 1) * 0.9);

                    Vec3d spawn = user.getPos()
                            .add(direction.multiply(1.6))
                            .add(side);

                    DonkeyEntity donkey = EntityType.DONKEY.create(
                            serverWorld,
                            SpawnReason.TRIGGERED
                    );

                    if (donkey == null) {
                        continue;
                    }

                    donkey.refreshPositionAndAngles(
                            spawn.x,
                            spawn.y,
                            spawn.z,
                            user.getYaw(),
                            0.0F
                    );

                    donkey.setCustomName(Text.literal("Renifer"));
                    donkey.setCustomNameVisible(true);
                    donkey.setAiDisabled(true);

                    serverWorld.spawnEntity(donkey);

                    RUNNING.put(
                            donkey.getUuid(),
                            new ReindeerRun(user.getUuid(), direction)
                    );
                }

                user.getItemCooldownManager().set(stack, 1600);
            }

            return ActionResult.SUCCESS;
        }
    }
}
