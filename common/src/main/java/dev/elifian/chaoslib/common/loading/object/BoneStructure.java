package dev.elifian.chaoslib.common.loading.object;

import dev.elifian.chaoslib.common.loading.json.raw.Bone;

import java.util.LinkedHashMap;
import java.util.Map;

public record BoneStructure(Bone self, Map<String, BoneStructure> children) {
    public BoneStructure(Bone self) {
        this(self, new LinkedHashMap<>());
    }
}
