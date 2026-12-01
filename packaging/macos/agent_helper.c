/*
 * Kumanda Agent: starts the Python agent as its child so macOS attributes the agent to Kumanda.
 *
 * macOS asks for privacy permissions (Accessibility, Automation, Local Network) in the name of the
 * "responsible" process. Run directly, the agent is a Python interpreter and the prompts name Python.
 * Started from this small binary inside "Kumanda Agent.app", the interpreter stays the responsible
 * child of Kumanda, so the prompts and the Login Items list show Kumanda instead.
 *
 * Usage (from the LaunchAgent): Kumanda Agent <python> <arguments for python...>
 * Signals are passed to the child; the exit status is the child's.
 */
#include <errno.h>
#include <signal.h>
#include <spawn.h>
#include <stdio.h>
#include <string.h>
#include <sys/wait.h>

extern char **environ;
static pid_t child = 0;

static void forward(int signal_number) {
    if (child > 0) kill(child, signal_number);
}

int main(int argc, char *argv[]) {
    if (argc < 2) {
        fprintf(stderr, "kullanım: %s <python> [argümanlar...]\n", argv[0]);
        return 64;
    }
    struct sigaction action;
    memset(&action, 0, sizeof action);
    action.sa_handler = forward;
    sigaction(SIGTERM, &action, NULL);
    sigaction(SIGINT, &action, NULL);
    sigaction(SIGHUP, &action, NULL);

    int result = posix_spawn(&child, argv[1], NULL, NULL, &argv[1], environ);
    if (result != 0) {
        fprintf(stderr, "Kumanda ajanı başlatılamadı: %s\n", strerror(result));
        return 70;
    }
    int status = 0;
    while (waitpid(child, &status, 0) < 0) {
        if (errno != EINTR) return 70;
    }
    if (WIFEXITED(status)) return WEXITSTATUS(status);
    if (WIFSIGNALED(status)) return 128 + WTERMSIG(status);
    return 70;
}
