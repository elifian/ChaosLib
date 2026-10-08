layout(std430, binding = CHAOS_BINDING_ENGINE_HIDDEN_SECTIONS) readonly buffer ChaosEngineHiddenSections {
    uint hiddenSections[];
};

uniform int SectionCullEnabled;
uniform ivec3 SectionGridOrigin;
uniform ivec3 SectionGridSize;

bool chaosEngineSectionHidden(ivec3 blockPos) {
    if (SectionCullEnabled == 0) {
        return false;
    }
    ivec3 cell = (blockPos >> 4) - SectionGridOrigin;
    if (any(lessThan(cell, ivec3(0))) || any(greaterThanEqual(cell, SectionGridSize))) {
        return false;
    }
    int bit = (cell.y * SectionGridSize.z + cell.z) * SectionGridSize.x + cell.x;
    return ((hiddenSections[bit >> 5] >> uint(bit & 31)) & 1u) != 0u;
}
