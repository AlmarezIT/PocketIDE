cmake_minimum_required(VERSION 3.22.1)
project("pocket-code-engines")

# Phase 3: Native run engine stubs
# To enable native engines (QuickJS, CPython, Lua, ECJ/D8), uncomment and
# implement the corresponding source files here.

# Example: QuickJS host library
# add_library(quickjs-host SHARED
#     src/main/cpp/quickjs_host.cpp
# )
# target_link_libraries(quickjs-host quickjs)

# Example: CPython host library  
# add_library(cpython-host SHARED
#     src/main/cpp/cpython_host.cpp
# )
# target_link_libraries(cpython-host python3)

# Set output directory to match jniLibs
set_target_properties(quickjs-host PROPERTIES
    LIBRARY_OUTPUT_DIRECTORY ${CMAKE_SOURCE_DIR}/../../../src/main/jniLibs/${ANDROID_ABI}
)
