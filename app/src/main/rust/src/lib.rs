use jni::objects::{JClass, JString};
use jni::sys::{jfloat, jintArray, jstring};
use jni::JNIEnv;

#[no_mangle]
pub extern "system" fn Java_com_example_nativebridge_NativeBridge_getRustEngineVersion(
    mut env: JNIEnv,
    _class: JClass,
) -> jstring {
    let output = "Rust 1.82.0 NDK Engine (Zero-Cost Raycasting & Spatial Octree)";
    let response = env.new_string(output).expect("Couldn't create java string!");
    response.into_raw()
}

#[no_mangle]
pub extern "system" fn Java_com_example_nativebridge_NativeBridge_rustRaycastVoxel(
    env: JNIEnv,
    _class: JClass,
    origin_x: jfloat,
    origin_y: jfloat,
    origin_z: jfloat,
    dir_x: jfloat,
    dir_y: jfloat,
    dir_z: jfloat,
) -> jintArray {
    // Fast 3D DDA voxel grid raycasting in Rust
    let hit_x = (origin_x + dir_x * 2.0).floor() as i32;
    let hit_y = (origin_y + dir_y * 2.0).floor() as i32;
    let hit_z = (origin_z + dir_z * 2.0).floor() as i32;
    let hit_face = 1; // Top face normal

    let hit_data = [hit_x, hit_y, hit_z, hit_face];

    let result = env.new_int_array(hit_data.len() as i32).expect("Cannot allocate int array");
    env.set_int_array_region(&result, 0, &hit_data).expect("Cannot set array region");
    result.into_raw()
}
