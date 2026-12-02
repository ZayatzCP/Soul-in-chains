package com.soulinchains.arcaneartifacts.advancement;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.soulinchains.arcaneartifacts.ArcaneArtifacts;
import net.minecraft.advancements.CriterionTrigger;
import net.minecraft.advancements.critereon.ContextAwarePredicate;
import net.minecraft.advancements.critereon.EntityPredicate;
import net.minecraft.advancements.critereon.SimpleCriterionTrigger;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Optional;

/**
 * The mod's one advancement trigger, {@code arcane_artifacts:event}: the mod's code fires it where something happens
 * (a soul caught, a rite completed, a shield taking a blow). A criterion names the event and, optionally, the least value
 * it must reach ({@code min}) and a detail it must carry ({@code detail}: a glyph, a rite, a soul type...).
 */
public final class ModTriggers {
    public static final DeferredRegister<CriterionTrigger<?>> REGISTER = DeferredRegister.create(Registries.TRIGGER_TYPE, ArcaneArtifacts.MODID);
    public static final DeferredHolder<CriterionTrigger<?>, EventTrigger> EVENT = REGISTER.register("event", EventTrigger::new);

    private ModTriggers() {
    }

    public static final class EventTrigger extends SimpleCriterionTrigger<EventTrigger.Instance> {
        @Override
        public Codec<Instance> codec() {
            return Instance.CODEC;
        }

        public void trigger(ServerPlayer player, String event, int value, String detail) {
            trigger(player, instance -> instance.matches(event, value, detail));
        }

        public record Instance(Optional<ContextAwarePredicate> player, String event, Optional<Integer> min, Optional<String> detail)
                implements SimpleCriterionTrigger.SimpleInstance {
            public static final Codec<Instance> CODEC = RecordCodecBuilder.create(i -> i.group(
                    EntityPredicate.ADVANCEMENT_CODEC.optionalFieldOf("player").forGetter(Instance::player),
                    Codec.STRING.fieldOf("event").forGetter(Instance::event),
                    Codec.INT.optionalFieldOf("min").forGetter(Instance::min),
                    Codec.STRING.optionalFieldOf("detail").forGetter(Instance::detail)
            ).apply(i, Instance::new));

            public boolean matches(String event, int value, String detail) {
                return this.event.equals(event) && min.map(m -> value >= m).orElse(true) && this.detail.map(d -> d.equals(detail)).orElse(true);
            }
        }
    }
}
