#ifndef MODLOADER_API_H
#define MODLOADER_API_H

#include <stddef.h>
#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

#define MODLOADER_API_VERSION 1

#if defined(_WIN32)
#  define MODLOADER_EXPORT __declspec(dllexport)
#else
#  define MODLOADER_EXPORT __attribute__((visibility("default")))
#endif

typedef enum ModLogLevel {
    MOD_LOG_DEBUG = 0,
    MOD_LOG_INFO  = 1,
    MOD_LOG_WARN  = 2,
    MOD_LOG_ERROR = 3
} ModLogLevel;

typedef struct ModLoaderAPI {
    uint32_t api_version;
    uint32_t struct_size;
    void (*log)(ModLogLevel level, const char* mod_id, const char* message);
} ModLoaderAPI;

typedef int  (*ModInitFn)(const ModLoaderAPI* api);
typedef void (*ModShutdownFn)(void);

#define MODLOADER_SYMBOL_INIT     "mod_init"
#define MODLOADER_SYMBOL_SHUTDOWN "mod_shutdown"

#ifdef __cplusplus
}
#endif

#endif
