#!/data/data/com.termux/files/usr/bin/bash
# 构建 llama.cpp OpenCL 后端（Adreno 730 实验构建）
# 说明：
#  - 需要 Termux 包: opencl-headers (提供 $PREFIX/include/CL/*.h)
#  - OpenCL 库使用设备自带 /vendor/lib64/libOpenCL.so（仅链接期使用，运行期需在
#    unrestricted linker namespace 下启动，见 start-opencl.sh）
#  - 不下载 Qualcomm 预编译二进制内核库，使用源码内嵌内核（builtin kernels）
set -eu
AI_DIR="$HOME/ai"
SRC="$AI_DIR/llama.cpp"
BUILD="$SRC/build-opencl"

cmake -S "$SRC" -B "$BUILD" -G Ninja \
  -DCMAKE_BUILD_TYPE=Release \
  -DGGML_NATIVE=ON -DGGML_OPENMP=ON \
  -DGGML_OPENCL=ON \
  -DOpenCL_INCLUDE_DIR="$PREFIX/include" \
  -DOpenCL_LIBRARY=/vendor/lib64/libOpenCL.so \
  -DGGML_OPENCL_EMBED_KERNELS=ON \
  -DGGML_OPENCL_USE_ADRENO_KERNELS=ON \
  -DGGML_OPENCL_USE_ADRENO_BIN_KERNELS=OFF \
  -DGGML_OPENCL_ADRENO_BIN_KERNELS_FETCH=OFF \
  -DGGML_OPENCL_TARGET_VERSION=300 \
  -DPython3_EXECUTABLE="$PREFIX/bin/python3" \
  -DLLAMA_BUILD_EXAMPLES=OFF -DLLAMA_BUILD_APP=OFF \
  -DLLAMA_BUILD_SERVER=ON -DLLAMA_BUILD_TESTS=OFF \
  -DLLAMA_USE_PREBUILT_UI=OFF -DLLAMA_BUILD_UI=OFF

cmake --build "$BUILD" -j "${JOBS:-4}"
echo "build done: $BUILD/bin"
ls -la "$BUILD/bin" | head -30
