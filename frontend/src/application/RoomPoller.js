export class RoomPoller {
    #poll;
    #onError;
    #intervalMs;
    #setInterval;
    #clearInterval;
    #intervalId = null;
    #running = false;
    #stopped = true;

    constructor(poll, {
        intervalMs = 1000,
        setIntervalImplementation = globalThis.setInterval,
        clearIntervalImplementation = globalThis.clearInterval,
        onError = (error) => console.error(error),
    } = {}) {
        if (typeof poll !== "function") {
            throw new TypeError("poll must be a function");
        }
        if (!Number.isFinite(intervalMs) || intervalMs <= 0) {
            throw new RangeError("intervalMs must be a positive number");
        }
        if (typeof setIntervalImplementation !== "function"
                || typeof clearIntervalImplementation !== "function") {
            throw new TypeError("timer implementations must be functions");
        }
        if (typeof onError !== "function") {
            throw new TypeError("onError must be a function");
        }
        this.#poll = poll;
        this.#onError = onError;
        this.#intervalMs = intervalMs;
        this.#setInterval = setIntervalImplementation;
        this.#clearInterval = clearIntervalImplementation;
    }

    start() {
        if (this.#stopped) {
            this.#stopped = false;
            this.#intervalId = this.#setInterval.call(
                globalThis,
                () => this.#run(),
                this.#intervalMs,
            );
        }
    }

    stop() {
        this.#stopped = true;
        if (this.#intervalId !== null) {
            this.#clearInterval.call(globalThis, this.#intervalId);
            this.#intervalId = null;
        }
    }

    async #run() {
        if (this.#stopped || this.#running) {
            return;
        }
        this.#running = true;
        try {
            await this.#poll();
        } catch (error) {
            this.#onError(error);
        } finally {
            this.#running = false;
        }
    }
}
