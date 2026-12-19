#ifndef MODLOADER_LOADER_H
#define MODLOADER_LOADER_H

#ifdef __cplusplus
extern "C" {
#endif

int modloader_load_dir(const char* dir);
void modloader_unload_all(void);
int modloader_loaded_count(void);
const char* modloader_loaded_id(int index);

#ifdef __cplusplus
}
#endif

#endif
