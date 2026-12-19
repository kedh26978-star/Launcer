#include <jni.h>
#include <android/log.h>

#include <dlfcn.h>
#include <fcntl.h>
#include <signal.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/syscall.h>
#include <ucontext.h>
#include <unistd.h>

#include "modloader/loader.h"

#define TAG "ModLoader"

namespace {

char g_crash_path[512] = {0};
struct sigaction g_old[65];

void wr(int fd, const char* s) {
    ssize_t r = write(fd, s, strlen(s));
    (void) r;
}

void describe(int fd, const char* label, uintptr_t addr) {
    char buf[700];
    Dl_info di;
    if (addr && dladdr(reinterpret_cast<void*>(addr), &di) && di.dli_fname) {
        snprintf(buf, sizeof buf, "  %s pc=0x%lx  %s+0x%lx  %s\n", label,
                 (unsigned long) addr, di.dli_fname,
                 (unsigned long) (addr - reinterpret_cast<uintptr_t>(di.dli_fbase)),
                 di.dli_sname ? di.dli_sname : "");
    } else {
        snprintf(buf, sizeof buf, "  %s pc=0x%lx (modul tidak dikenal)\n", label,
                 (unsigned long) addr);
    }
    wr(fd, buf);
}

void crash_handler(int sig, siginfo_t* info, void* ctx) {
    int fd = open(g_crash_path, O_WRONLY | O_CREAT | O_APPEND, 0644);
    if (fd >= 0) {
        char buf[256];
        snprintf(buf, sizeof buf,
                 "NATIVE CRASH sinyal=%d kode=%d alamat_fault=%p tid=%ld\n", sig,
                 info ? info->si_code : -1, info ? info->si_addr : nullptr,
                 (long) syscall(SYS_gettid));
        wr(fd, buf);
#if defined(__aarch64__)
        ucontext_t* uc = static_cast<ucontext_t*>(ctx);
        uintptr_t pc = uc->uc_mcontext.pc;
        uintptr_t lr = uc->uc_mcontext.regs[30];
        uintptr_t fp = uc->uc_mcontext.regs[29];
        uintptr_t sp = uc->uc_mcontext.sp;
        describe(fd, "PC", pc);
        describe(fd, "LR", lr);
        for (int i = 0; i < 24; ++i) {
            if (fp == 0 || (fp & 7) != 0 || fp < sp || fp - sp > (1u << 24)) break;
            uintptr_t* frame = reinterpret_cast<uintptr_t*>(fp);
            uintptr_t next = frame[0];
            uintptr_t ret = frame[1];
            describe(fd, "F ", ret);
            if (next <= fp) break;
            fp = next;
        }
#else
        (void) ctx;
#endif
        close(fd);
    }
    if (sig > 0 && sig < 65) sigaction(sig, &g_old[sig], nullptr);
}

void on_exit_hook() {
    int fd = open(g_crash_path, O_WRONLY | O_CREAT | O_APPEND, 0644);
    if (fd >= 0) {
        wr(fd, "EXIT: exit() dipanggil (proses keluar sendiri, bukan karena sinyal)\n");
        close(fd);
    }
}

void install(const char* path) {
    strncpy(g_crash_path, path, sizeof(g_crash_path) - 1);
    struct sigaction sa;
    memset(&sa, 0, sizeof sa);
    sa.sa_sigaction = crash_handler;
    sa.sa_flags = SA_SIGINFO | SA_ONSTACK;
    sigemptyset(&sa.sa_mask);
    const int sigs[] = {SIGSEGV, SIGABRT, SIGBUS, SIGILL, SIGFPE, SIGTRAP};
    for (int s : sigs) sigaction(s, &sa, &g_old[s]);
    atexit(on_exit_hook);
}

}  // namespace

extern "C" JNIEXPORT jint JNICALL JNI_OnLoad(JavaVM*, void*) {
    __android_log_print(ANDROID_LOG_INFO, TAG, "libmodloader.so ter-load (JNI_OnLoad)");
    return JNI_VERSION_1_6;
}

extern "C" JNIEXPORT jint JNICALL
Java_dev_modloader_launcher_NativeBridge_loadMods(JNIEnv* env, jclass, jstring jdir) {
    const char* dir = env->GetStringUTFChars(jdir, nullptr);
    int n = modloader_load_dir(dir);
    __android_log_print(ANDROID_LOG_INFO, TAG, "%d mod dimuat dari %s", n, dir);
    env->ReleaseStringUTFChars(jdir, dir);
    return n;
}

extern "C" JNIEXPORT void JNICALL
Java_dev_modloader_launcher_NativeBridge_unloadMods(JNIEnv*, jclass) {
    modloader_unload_all();
}

extern "C" JNIEXPORT void JNICALL
Java_dev_modloader_launcher_NativeBridge_installCrashHandler(JNIEnv* env, jclass,
                                                             jstring jpath) {
    const char* p = env->GetStringUTFChars(jpath, nullptr);
    install(p);
    env->ReleaseStringUTFChars(jpath, p);
}
