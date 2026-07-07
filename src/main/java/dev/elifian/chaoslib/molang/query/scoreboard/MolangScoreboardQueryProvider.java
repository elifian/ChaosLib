package dev.elifian.chaoslib.molang.query.scoreboard;

import dev.elifian.chaoslib.molang.MolangQueryNames;
import dev.elifian.chaoslib.molang.MolangQueryProvider;
import dev.elifian.chaoslib.molang.MolangRuntime;
import net.minecraft.entity.Entity;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardObjective;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public final class MolangScoreboardQueryProvider implements MolangQueryProvider {
    public interface Access {
        @Nullable Integer getScore(String objective, String scoreHolder);

        @Nullable String getCurrentScoreHolder();
    }

    private final @Nullable Entity entity;
    private final @Nullable Access access;

    public MolangScoreboardQueryProvider(@Nullable Entity entity) {
        this.entity = entity;
        this.access = entity == null ? null : new Access() {
            @Override
            public @Nullable Integer getScore(String objectiveName, String scoreHolder) {
                Scoreboard scoreboard = entity.getWorld().getScoreboard();
                ScoreboardObjective objective = scoreboard.getNullableObjective(objectiveName);
                if (objective == null || scoreHolder.isEmpty() || !scoreboard.playerHasObjective(scoreHolder, objective)) {
                    return null;
                }
                return scoreboard.getPlayerScore(scoreHolder, objective).getScore();
            }

            @Override
            public @Nullable String getCurrentScoreHolder() {
                return entity.getEntityName();
            }
        };
    }

    public MolangScoreboardQueryProvider(@Nullable Access access) {
        this.entity = null;
        this.access = access;
    }

    @Override
    public @Nullable MolangRuntime.MolangValue callQuery(String normalizedName, List<MolangRuntime.MolangValue> args) {
        if (this.access == null || !MolangQueryNames.SCOREBOARD.equals(normalizedName) || args.isEmpty()) {
            return null;
        }

        String scoreHolder = args.size() >= 2 ? args.get(1).asString() : this.access.getCurrentScoreHolder();
        if (scoreHolder.isEmpty()) {
            return MolangRuntime.MolangValue.ZERO;
        }

        Integer score = this.access.getScore(args.get(0).asString(), scoreHolder);
        if (score == null) {
            return MolangRuntime.MolangValue.ZERO;
        }
        return MolangRuntime.MolangValue.number(score);
    }
}
