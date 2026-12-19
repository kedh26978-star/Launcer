#include "modloader/api.h"

#include <cstddef>

static const char* kModId = "hello_mod";

extern "C" MODLOADER_EXPORT int mod_init(const ModLoaderAPI* api) {
    if (!api || api->api_version != MODLOADER_API_VERSION) return 1;
    if (api->struct_size < offsetof(ModLoaderAPI, log) + sizeof(api->log)) return 2;

    api->log(MOD_LOG_INFO, kModId, "Halo dari hello_mod! Loader <-> mod jalan.");
    return 0;
}

extern "C" MODLOADER_EXPORT void mod_shutdown(void) {
}
