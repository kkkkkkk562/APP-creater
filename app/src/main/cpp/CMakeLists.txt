cmake_minimum_required(VERSION 3.22.1)

project("droidstudio_native")

# Set C++20 standard
set(CMAKE_CXX_STANDARD 20)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

# Compile flags
set(CMAKE_CXX_FLAGS "${CMAKE_CXX_FLAGS} -O3 -Wall -Wextra -fPIC")

# Add native shared library
add_library(
    native-lib
    SHARED
    native-lib.cpp
)

# Find and link Android NDK libraries
find_library(log-lib log)
find_library(android-lib android)
find_library(gles-lib GLESv3)

target_link_libraries(
    native-lib
    ${log-lib}
    ${android-lib}
    ${gles-lib}
)
