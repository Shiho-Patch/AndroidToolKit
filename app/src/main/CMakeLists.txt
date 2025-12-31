cmake_minimum_required(VERSION 3.4.1)

project(androidtoolkit_native)

add_library(androidtoolkit_native SHARED cpp/androidtoolkit_native.cpp)

find_library(log-lib log)

# Set linker flags for 16 KB page alignment compatibility (LLVM lld syntax)
set_target_properties(androidtoolkit_native PROPERTIES
    LINK_FLAGS "-Wl,-z,max-page-size=16384 -Wl,-z,common-page-size=16384"
)

target_link_libraries(androidtoolkit_native ${log-lib}) 