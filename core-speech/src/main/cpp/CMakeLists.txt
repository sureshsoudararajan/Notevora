cmake_minimum_required(VERSION 3.22.1)
project(notely_whisper LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

set(BUILD_SHARED_LIBS OFF CACHE BOOL "" FORCE)
set(GGML_OPENMP OFF CACHE BOOL "" FORCE)
set(GGML_LLAMAFILE OFF CACHE BOOL "" FORCE)
set(GGML_NATIVE OFF CACHE BOOL "" FORCE)
set(WHISPER_BUILD_TESTS OFF CACHE BOOL "" FORCE)
set(WHISPER_BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
set(WHISPER_BUILD_SERVER OFF CACHE BOOL "" FORCE)

add_subdirectory(whisper.cpp EXCLUDE_FROM_ALL)

# Always optimize Whisper/GGML inference (-O3) even in Debug APK so transcription is responsive
target_compile_options(ggml PRIVATE -O3)
target_compile_options(whisper PRIVATE -O3)

add_library(
    notely_whisper
    SHARED
    notely_whisper_jni.cpp
)

target_include_directories(
    notely_whisper
    PRIVATE
    ${CMAKE_CURRENT_SOURCE_DIR}/whisper.cpp/include
    ${CMAKE_CURRENT_SOURCE_DIR}/whisper.cpp/ggml/include
)

target_compile_options(notely_whisper PRIVATE -O3 -ffunction-sections -fdata-sections)
if(NOT CMAKE_BUILD_TYPE STREQUAL "Debug")
    target_link_options(notely_whisper PRIVATE -Wl,--gc-sections)
endif()

find_library(log-lib log)

target_link_libraries(
    notely_whisper
    PRIVATE
    whisper
    ${log-lib}
)
