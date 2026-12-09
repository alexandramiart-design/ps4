#include <SDL2/SDL.h>
#include <orbis/libkernel.h>
#include <cstdio>

static const int WIDTH = 1920;
static const int HEIGHT = 1080;

int main(int, char**) {
    setvbuf(stdout, nullptr, _IONBF, 0);

    if (SDL_Init(SDL_INIT_VIDEO | SDL_INIT_JOYSTICK) != 0) {
        std::printf("AndroidPS4: SDL init failed: %s\n", SDL_GetError());
        for (;;) sceKernelUsleep(1000000);
    }

    SDL_Window* window = SDL_CreateWindow(
        "AndroidPS4", SDL_WINDOWPOS_UNDEFINED, SDL_WINDOWPOS_UNDEFINED,
        WIDTH, HEIGHT, 0);
    if (!window) {
        std::printf("AndroidPS4: window failed: %s\n", SDL_GetError());
        for (;;) sceKernelUsleep(1000000);
    }

    SDL_Surface* surface = SDL_GetWindowSurface(window);
    SDL_Renderer* renderer = SDL_CreateSoftwareRenderer(surface);
    if (!renderer) {
        std::printf("AndroidPS4: renderer failed: %s\n", SDL_GetError());
        for (;;) sceKernelUsleep(1000000);
    }

    int selected = 0;
    const int count = 5;
    bool running = true;
    SDL_Event event;

    while (running) {
        while (SDL_PollEvent(&event)) {
            if (event.type == SDL_QUIT) running = false;
            if (event.type == SDL_KEYDOWN) {
                if (event.key.keysym.sym == SDLK_ESCAPE) running = false;
                if (event.key.keysym.sym == SDLK_UP && selected > 0) --selected;
                if (event.key.keysym.sym == SDLK_DOWN && selected < count - 1) ++selected;
            }
            if (event.type == SDL_JOYHATMOTION) {
                if (event.jhat.value & SDL_HAT_UP && selected > 0) --selected;
                if (event.jhat.value & SDL_HAT_DOWN && selected < count - 1) ++selected;
            }
        }

        SDL_SetRenderDrawColor(renderer, 7, 13, 30, 255);
        SDL_RenderClear(renderer);

        SDL_Rect header{70, 55, 1780, 130};
        SDL_SetRenderDrawColor(renderer, 20, 38, 72, 255);
        SDL_RenderFillRect(renderer, &header);

        SDL_Rect logo{100, 82, 70, 70};
        SDL_SetRenderDrawColor(renderer, 54, 133, 232, 255);
        SDL_RenderFillRect(renderer, &logo);

        for (int i = 0; i < count; ++i) {
            SDL_Rect item{100, 245 + i * 145, 1720, 105};
            if (i == selected) SDL_SetRenderDrawColor(renderer, 40, 100, 184, 255);
            else SDL_SetRenderDrawColor(renderer, 18, 30, 53, 255);
            SDL_RenderFillRect(renderer, &item);
            SDL_Rect marker{125, 270 + i * 145, 12, 55};
            SDL_SetRenderDrawColor(renderer, i == selected ? 120 : 70, 170, 245, 255);
            SDL_RenderFillRect(renderer, &marker);
        }

        SDL_Rect footer{70, 970, 1780, 55};
        SDL_SetRenderDrawColor(renderer, 20, 38, 72, 255);
        SDL_RenderFillRect(renderer, &footer);

        SDL_UpdateWindowSurface(window);
        SDL_Delay(16);
    }

    SDL_Quit();
    return 0;
}
