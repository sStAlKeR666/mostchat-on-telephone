cmake_minimum_required(VERSION 3.18.1)
project("mostchat_native")

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

add_library(mostchat_native SHARED mostchat_native.cpp)
find_library(log-lib log)
target_link_libraries(mostchat_native ${log-lib})
