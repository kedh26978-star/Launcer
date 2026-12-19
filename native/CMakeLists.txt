cmake_minimum_required(VERSION 3.18)
project(modloader CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_CXX_VISIBILITY_PRESET hidden)
set(CMAKE_VISIBILITY_INLINES_HIDDEN ON)

set(MODLOADER_INCLUDE ${CMAKE_CURRENT_SOURCE_DIR}/include)

add_library(modloader SHARED src/loader.cpp src/android_entry.cpp)
target_include_directories(modloader PUBLIC ${MODLOADER_INCLUDE})
target_link_libraries(modloader PRIVATE ${CMAKE_DL_LIBS} log)
set_target_properties(modloader PROPERTIES CXX_VISIBILITY_PRESET default)

add_library(hello_mod SHARED ../mods/hello_mod/hello_mod.cpp)
target_include_directories(hello_mod PRIVATE ${MODLOADER_INCLUDE})
set_target_properties(hello_mod PROPERTIES OUTPUT_NAME mod_hello)
