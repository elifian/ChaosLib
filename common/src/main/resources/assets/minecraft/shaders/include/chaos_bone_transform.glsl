mat4 chaos_boneLocalMatrix(mat4 pose) {
    vec3 position = vec3(-pose[0].x, pose[0].y, pose[0].z) / 16.0;
    vec3 pivot = pose[1].xyz / 16.0;
    vec3 c = cos(pose[2].xyz);
    vec3 s = sin(pose[2].xyz);
    mat3 rotationX = mat3(1.0, 0.0, 0.0, 0.0, c.x, s.x, 0.0, -s.x, c.x);
    mat3 rotationY = mat3(c.y, 0.0, -s.y, 0.0, 1.0, 0.0, s.y, 0.0, c.y);
    mat3 rotationZ = mat3(c.z, s.z, 0.0, -s.z, c.z, 0.0, 0.0, 0.0, 1.0);
    mat3 rotation = rotationZ * rotationY * rotationX;
    mat3 linear = mat3(rotation[0] * pose[3].x, rotation[1] * pose[3].y, rotation[2] * pose[3].z);
    return mat4(vec4(linear[0], 0.0), vec4(linear[1], 0.0), vec4(linear[2], 0.0),
            vec4(position + pivot - linear * pivot, 1.0));
}
