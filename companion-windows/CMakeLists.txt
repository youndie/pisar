# The capture companion for Windows (research D7, B-66): WASAPI loopback and the microphone, streamed to the
# app over the companion protocol, as companion-macos does on macOS. MSVC and the Windows SDK; nothing else.
#
#   cmake -S companion-windows -B companion-windows/build
#   cmake --build companion-windows/build --config Release
#   ctest --test-dir companion-windows/build -C Release --output-on-failure
cmake_minimum_required(VERSION 3.24)
project(pisar_companion_windows LANGUAGES CXX)

set(CMAKE_CXX_STANDARD 20)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
# One executable with no runtime to ship beside it.
set(CMAKE_MSVC_RUNTIME_LIBRARY "MultiThreaded$<$<CONFIG:Debug>:Debug>")

add_compile_definitions(UNICODE _UNICODE WIN32_LEAN_AND_MEAN NOMINMAX _WIN32_WINNT=0x0A00)
add_compile_options(/W4 /WX /permissive- /utf-8 /EHsc)

add_library(companion STATIC
    src/protocol/Json.cpp
    src/protocol/Protocol.cpp
    src/session/Session.cpp
    src/capture/Sources.cpp
    src/capture/Wasapi.cpp
)
target_include_directories(companion PUBLIC src)
target_link_libraries(companion PUBLIC ole32 uuid mmdevapi avrt version propsys)

add_executable(pisar-companion src/main.cpp)
target_link_libraries(pisar-companion PRIVATE companion)

enable_testing()
add_executable(companion-tests tests/Tests.cpp)
target_link_libraries(companion-tests PRIVATE companion)
target_compile_definitions(companion-tests PRIVATE
    PISAR_FIXTURES="${CMAKE_CURRENT_SOURCE_DIR}/../protocol/fixtures"
    PISAR_COMPANION_EXE="$<TARGET_FILE:pisar-companion>")
add_dependencies(companion-tests pisar-companion)
add_test(NAME companion-tests COMMAND companion-tests)
