package dev.elifian.chaoslib.common.engine.gpu;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ChaosGpuPipelineDescriptor {
    private final String label;
    private final ChaosGpuShaderSource vertex;
    private final ChaosGpuShaderSource fragment;
    private final ChaosGpuShaderSource compute;
    private ChaosGpuShaderSource geometry;
    private ChaosGpuShaderSource tessellationControl;
    private ChaosGpuShaderSource tessellationEvaluation;
    private final Map<String, Integer> attributeLocations = new LinkedHashMap<>();
    private final Map<String, Integer> fragmentOutputs = new LinkedHashMap<>();
    private final List<String> feedbackVaryings = new ArrayList<>();
    private ChaosGpuRenderState renderState;

    private ChaosGpuPipelineDescriptor(String label, ChaosGpuShaderSource vertex,
                                       ChaosGpuShaderSource fragment, ChaosGpuShaderSource compute) {
        this.label = label;
        this.vertex = vertex;
        this.fragment = fragment;
        this.compute = compute;
    }

    public static ChaosGpuPipelineDescriptor draw(String label, ChaosGpuShaderSource vertex, ChaosGpuShaderSource fragment) {
        return new ChaosGpuPipelineDescriptor(label, vertex, fragment, null);
    }

    public static ChaosGpuPipelineDescriptor vertexOnly(String label, ChaosGpuShaderSource vertex) {
        return new ChaosGpuPipelineDescriptor(label, vertex, null, null);
    }

    public static ChaosGpuPipelineDescriptor compute(String label, ChaosGpuShaderSource compute) {
        return new ChaosGpuPipelineDescriptor(label, null, null, compute);
    }

    public ChaosGpuPipelineDescriptor attribute(String name, int location) {
        this.attributeLocations.put(name, location);
        return this;
    }

    public ChaosGpuPipelineDescriptor geometry(ChaosGpuShaderSource geometry) {
        this.geometry = geometry;
        return this;
    }

    public ChaosGpuPipelineDescriptor tessellation(ChaosGpuShaderSource control, ChaosGpuShaderSource evaluation) {
        this.tessellationControl = control;
        this.tessellationEvaluation = evaluation;
        return this;
    }

    public ChaosGpuPipelineDescriptor fragmentOutput(String name, int location) {
        this.fragmentOutputs.put(name, location);
        return this;
    }

    public ChaosGpuPipelineDescriptor feedback(String... varyings) {
        this.feedbackVaryings.addAll(List.of(varyings));
        return this;
    }

    public ChaosGpuPipelineDescriptor renderState(ChaosGpuRenderState state) {
        this.renderState = state;
        return this;
    }

    public String label() {
        return this.label;
    }

    public ChaosGpuShaderSource vertex() {
        return this.vertex;
    }

    public ChaosGpuShaderSource fragment() {
        return this.fragment;
    }

    public ChaosGpuShaderSource compute() {
        return this.compute;
    }

    public ChaosGpuShaderSource geometry() {
        return this.geometry;
    }

    public ChaosGpuShaderSource tessellationControl() {
        return this.tessellationControl;
    }

    public ChaosGpuShaderSource tessellationEvaluation() {
        return this.tessellationEvaluation;
    }

    public Map<String, Integer> attributeLocations() {
        return this.attributeLocations;
    }

    public Map<String, Integer> fragmentOutputs() {
        return this.fragmentOutputs;
    }

    public List<String> feedbackVaryings() {
        return this.feedbackVaryings;
    }

    public ChaosGpuRenderState renderState() {
        return this.renderState;
    }
}
