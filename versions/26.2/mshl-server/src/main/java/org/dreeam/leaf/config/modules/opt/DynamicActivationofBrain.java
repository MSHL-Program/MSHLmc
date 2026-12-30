package org.dreeam.leaf.config.modules.opt;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import org.dreeam.leaf.config.ConfigModule;
import org.dreeam.leaf.config.ConfigCategory;
import org.dreeam.leaf.config.LeafConfig;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public class DynamicActivationofBrain extends ConfigModule {

    public String basePath() {
        return ConfigCategory.PERF.basePath() + ".dab";
    }

    public static boolean enabled = false;
    public static double startDistance = 12.0;
    public static double startDistanceSquared;
    public static int maximumActivationPrio = 20;
    public static double activationDistanceMod = 8.0;
    public static boolean dontEnableIfInWater = false;
    public static List<String> blackedEntities = new ArrayList<>(Arrays.asList(
        "villager",
        "axolotl",
        "hoglin",
        "zombified_piglin",
        "goat"
    ));

    @Override
    public void onLoaded() {
        globalConfig.addComment(basePath(), """
                플레이어에게서 멀리 있는 몹의 AI를 덜 자주 처리합니다.
                켜면 멀리 있는 몹이 느리게 반응하므로 바닐라와 동작이 달라집니다.""");

        enabled = globalConfig.getBoolean(basePath() + ".enabled", enabled);
        dontEnableIfInWater = globalConfig.getBoolean(basePath() + ".dont-enable-if-in-water", dontEnableIfInWater, """
                켜면 물속에 있는 비수중 엔티티에는 이 기능을 적용하지 않습니다.
                멀리 있는 몹이 물에서 익사하는 문제를 막을 수 있습니다.""");
        startDistance = globalConfig.getDouble(basePath() + ".start-distance", startDistance, "플레이어에게서 몇 블록 떨어진 몹부터 적용할지 정합니다.");
        maximumActivationPrio = globalConfig.getInt(basePath() + ".max-tick-freq", maximumActivationPrio, "가장 멀리 있는 몹의 AI를 몇 틱마다 처리할지 정합니다. 20은 1초입니다.");
        activationDistanceMod = globalConfig.getDouble(basePath() + ".activation-dist-mod", activationDistanceMod, """
            This value defines how much distance modifies an entity's
            tick frequency. freq = (distanceToPlayer^2) / (2^value)",
            If you want further away entities to tick less often, use 7.
            If you want further away entities to tick more often, try 9.""");
        blackedEntities = globalConfig.getList(basePath() + ".blacklisted-entities", blackedEntities,
            "이 기능을 적용하지 않을 엔티티 목록입니다.");

        startDistanceSquared = startDistance * startDistance;
    }

    @Override
    public void onPostLoaded() {
        for (EntityType<?> entityType : BuiltInRegistries.ENTITY_TYPE) {
            entityType.dabEnabled = true; // reset all, before setting the ones to true
        }

        final String DEFAULT_PREFIX = Identifier.DEFAULT_NAMESPACE + Identifier.NAMESPACE_SEPARATOR;

        for (String name : blackedEntities) {
            // Be compatible with both `minecraft:example` and `example` syntax
            // If unknown, show user config value in the logger instead of parsed result
            String lowerName = name.toLowerCase(Locale.ROOT);
            String typeId = lowerName.startsWith(DEFAULT_PREFIX) ? lowerName : DEFAULT_PREFIX + lowerName;

            EntityType.byString(typeId).ifPresentOrElse(entityType ->
                    entityType.dabEnabled = false,
                () -> LeafConfig.LOGGER.warn("Skip unknown entity {}, in {}", name, basePath() + ".blacklisted-entities")
            );
        }
    }
}
