package org.dreeam.leaf.config.modules.opt.world;

import org.dreeam.leaf.config.*;
import org.dreeam.leaf.config.annotations.*;

@ConfigClassInfo(category = ConfigCategory.PERF, name = "max-projectile-chunk-loads")
public final class MaxProjectileChunkLoads implements WorldConfigModule {

    @ConfigInfo(name = "per-tick")
    public int perTick = -1; // MSHL - vanilla default - projectiles over the limit stop in the air forever

    @ConfigInfo(name = "per-projectile.max")
    public int max = -1; // MSHL - vanilla default

    @ConfigInfo(name = "per-projectile.reset-movement-after-reach-limit")
    public boolean resetMovementAfterReachLimit = false;

    @ConfigInfo(name = "per-projectile.remove-from-world-after-reach-limit")
    public boolean removeFromWorldAfterReachLimit = false;
}
