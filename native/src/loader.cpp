#include "modloader/loader.h"
#include "modloader/api.h"

#include <dirent.h>
#include <dlfcn.h>

#include <algorithm>
#include <cstdio>
#include <mutex>
#include <string>
#include <vector>

#ifdef __ANDROID__
#  include <android/log.h>
#endif

namespace {

struct LoadedMod {
    std::string id;
    std::string path;
    void*          handle   = nullptr;
    ModShutdownFn  shutdown = nullptr;
};

std::mutex             g_mutex;
std::vector<LoadedMod> g_mods;

constexpr const char* kLoaderTag = "ModLoader";

void platform_log(ModLogLevel level, const char* tag, const char* msg) {
#ifdef __ANDROID__
    static const int prio[] = {ANDROID_LOG_DEBUG, ANDROID_LOG_INFO,
                               ANDROID_LOG_WARN, ANDROID_LOG_ERROR};
    __android_log_print(prio[level], tag, "%s", msg);
#else
    static const char* names[] = {"D", "I", "W", "E"};
    std::fprintf(stderr, "[%s] %s: %s\n", names[level], tag, msg);
#endif
}

void api_log(ModLogLevel level, const char* mod_id, const char* message) {
    if (level < MOD_LOG_DEBUG || level > MOD_LOG_ERROR) level = MOD_LOG_INFO;
    std::string tag = std::string("Mod/") + (mod_id ? mod_id : "?");
    platform_log(level, tag.c_str(), message ? message : "(null)");
}

const ModLoaderAPI* get_api() {
    static const ModLoaderAPI api = {
        MODLOADER_API_VERSION,
        static_cast<uint32_t>(sizeof(ModLoaderAPI)),
        &api_log,
    };
    return &api;
}

void logf(ModLogLevel level, const char* fmt, const std::string& a,
          const std::string& b = std::string()) {
    char buf[1024];
    std::snprintf(buf, sizeof(buf), fmt, a.c_str(), b.c_str());
    platform_log(level, kLoaderTag, buf);
}

bool is_mod_file(const std::string& name) {
    bool so = name.size() > 3 && name.compare(name.size() - 3, 3, ".so") == 0;
    bool prefixed = name.rfind("libmod_", 0) == 0 || name.rfind("mod_", 0) == 0;
    return so && prefixed;
}

bool already_loaded(const std::string& id) {
    for (const auto& m : g_mods)
        if (m.id == id) return true;
    return false;
}

}  // namespace

extern "C" int modloader_load_dir(const char* dir) {
    if (!dir) return 0;
    std::lock_guard<std::mutex> lock(g_mutex);

    DIR* d = opendir(dir);
    if (!d) {
        logf(MOD_LOG_WARN, "Folder mod tidak bisa dibuka: %s", dir);
        return 0;
    }

    std::vector<std::string> files;
    while (dirent* e = readdir(d)) {
        std::string name = e->d_name;
        if (is_mod_file(name)) files.push_back(name);
    }
    closedir(d);
    std::sort(files.begin(), files.end());

    int loaded = 0;
    for (const auto& file : files) {
        std::string id   = file.substr(0, file.size() - 3);
        std::string path = std::string(dir) + "/" + file;
        if (already_loaded(id)) continue;

        void* h = dlopen(path.c_str(), RTLD_NOW | RTLD_LOCAL);
        if (!h) {
            const char* err = dlerror();
            logf(MOD_LOG_ERROR, "dlopen gagal (%s): %s", file, err ? err : "?");
            continue;
        }

        auto init = reinterpret_cast<ModInitFn>(dlsym(h, MODLOADER_SYMBOL_INIT));
        if (!init) {
            logf(MOD_LOG_ERROR, "%s tidak punya simbol 'mod_init'", file);
            dlclose(h);
            continue;
        }

        int rc = init(get_api());
        if (rc != 0) {
            logf(MOD_LOG_ERROR, "mod_init %s mengembalikan error: %s", file,
                 std::to_string(rc));
            dlclose(h);
            continue;
        }

        LoadedMod m;
        m.id       = id;
        m.path     = path;
        m.handle   = h;
        m.shutdown = reinterpret_cast<ModShutdownFn>(dlsym(h, MODLOADER_SYMBOL_SHUTDOWN));
        g_mods.push_back(std::move(m));
        logf(MOD_LOG_INFO, "Mod dimuat: %s", id);
        ++loaded;
    }
    return loaded;
}

extern "C" void modloader_unload_all(void) {
    std::lock_guard<std::mutex> lock(g_mutex);
    for (auto it = g_mods.rbegin(); it != g_mods.rend(); ++it) {
        if (it->shutdown) it->shutdown();
        dlclose(it->handle);
        logf(MOD_LOG_INFO, "Mod dibongkar: %s", it->id);
    }
    g_mods.clear();
}

extern "C" int modloader_loaded_count(void) {
    std::lock_guard<std::mutex> lock(g_mutex);
    return static_cast<int>(g_mods.size());
}

extern "C" const char* modloader_loaded_id(int index) {
    std::lock_guard<std::mutex> lock(g_mutex);
    if (index < 0 || index >= static_cast<int>(g_mods.size())) return nullptr;
    return g_mods[index].id.c_str();
}
