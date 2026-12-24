# Patched for Termux/Android: use the system shaderc package (libshaderc_combined.a)
# instead of building shaderc/glslang/spirv-tools from source.
# Original logic: build ggml-vulkan::shaderc via ExternalProject + FetchContent.
function(ggml_vk_add_shaderc)
    set(build_dir "${CMAKE_BINARY_DIR}/vk-shaderc")
    file(MAKE_DIRECTORY "${build_dir}/include")

    if(NOT EXISTS "$ENV{PREFIX}/lib/libshaderc_shared.so")
        message(FATAL_ERROR "system shaderc not found: $ENV{PREFIX}/lib/libshaderc_combined.a (run: pkg install shaderc spirv-headers spirv-tools)")
    endif()

    add_library(ggml-vulkan::shaderc SHARED IMPORTED)
    set_target_properties(ggml-vulkan::shaderc PROPERTIES
        INTERFACE_LINK_LIBRARIES "Threads::Threads;$ENV{PREFIX}/lib/libSPIRV-Tools-opt.a;$ENV{PREFIX}/lib/libSPIRV-Tools.a"
        INTERFACE_INCLUDE_DIRECTORIES "$ENV{PREFIX}/include;${build_dir}/include"
        IMPORTED_LOCATION "$ENV{PREFIX}/lib/libshaderc_shared.so")
endfunction()
