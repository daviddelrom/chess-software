import assert from "node:assert/strict";
import test from "node:test";
import { RoomPoller } from "../src/application/RoomPoller.js";

function createScheduler() {
    let nextId = 0;
    const callbacks = new Map();
    return {
        callbacks,
        setInterval(callback, delay) {
            const id = ++nextId;
            callbacks.set(id, { callback, delay });
            return id;
        },
        clearInterval(id) {
            callbacks.delete(id);
        },
        current() {
            return callbacks.values().next().value;
        },
    };
}

test("RoomPoller schedules one non-overlapping poll at a time and can stop", async () => {
    const scheduler = createScheduler();
    let calls = 0;
    let finishPoll;
    const poller = new RoomPoller(async () => {
        calls++;
        await new Promise((resolve) => {
            finishPoll = resolve;
        });
    }, {
        intervalMs: 1000,
        setIntervalImplementation: scheduler.setInterval,
        clearIntervalImplementation: scheduler.clearInterval,
    });

    poller.start();
    poller.start();
    assert.equal(scheduler.callbacks.size, 1);
    const timer = scheduler.current();
    assert.equal(timer.delay, 1000);
    const pending = timer.callback();
    assert.equal(calls, 1);
    await timer.callback();
    assert.equal(calls, 1);
    poller.start();
    assert.equal(scheduler.callbacks.size, 1);
    finishPoll();
    await pending;
    assert.equal(scheduler.callbacks.size, 1);

    poller.stop();
    assert.equal(scheduler.callbacks.size, 0);
});

test("RoomPoller reports a failed poll and continues at the next interval", async () => {
    const scheduler = createScheduler();
    const reported = [];
    const poller = new RoomPoller(async () => {
        throw new Error("backend unavailable");
    }, {
        intervalMs: 1000,
        setIntervalImplementation: scheduler.setInterval,
        clearIntervalImplementation: scheduler.clearInterval,
        onError: (error) => reported.push(error.message),
    });

    poller.start();
    await scheduler.current().callback();
    assert.deepEqual(reported, ["backend unavailable"]);
    assert.equal(scheduler.callbacks.size, 1);
    assert.equal(scheduler.current().delay, 1000);
    poller.stop();
});

test("RoomPoller calls browser timer functions with the global receiver", () => {
    let setReceiver;
    let clearReceiver;
    const poller = new RoomPoller(() => {}, {
        setIntervalImplementation: function setIntervalImplementation() {
            setReceiver = this;
            return 1;
        },
        clearIntervalImplementation: function clearIntervalImplementation() {
            clearReceiver = this;
        },
    });

    poller.start();
    poller.stop();
    assert.equal(setReceiver, globalThis);
    assert.equal(clearReceiver, globalThis);
});
