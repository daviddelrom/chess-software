import assert from "node:assert/strict";
import { createServer } from "node:http";
import { after, before, test } from "node:test";
import { FakeRoomServicePort } from "../src/testing/FakeRoomServicePort.js";
import { HttpRoomServiceAdapter, RoomServiceError } from "../src/infrastructure/HttpRoomServiceAdapter.js";
import { RoomUseCases } from "../src/application/RoomUseCases.js";

const createdRoom = {
    roomCode: "ABC123",
    gameId: "game-1",
    playerSessionId: "session-1",
    assignedSide: "WHITE",
};

let server;
let baseUrl;
let requests;

before(async () => {
    requests = [];
    server = createServer(async (request, response) => {
        let body = "";
        for await (const chunk of request) {
            body += chunk;
        }
        requests.push({
            method: request.method,
            url: request.url,
            authorization: request.headers.authorization,
            body: body === "" ? null : JSON.parse(body),
        });
        response.writeHead(201, { "Content-Type": "application/json" });
        response.end(JSON.stringify(createdRoom));
    });
    await new Promise((resolve) => server.listen(0, "127.0.0.1", resolve));
    baseUrl = `http://127.0.0.1:${server.address().port}`;
});

after(async () => {
    await new Promise((resolve, reject) => {
        server.close((error) => error ? reject(error) : resolve());
    });
});

test("RoomUseCases returns the same create-room result through fake and HTTP ports", async () => {
    const fakePort = new FakeRoomServicePort({ createRoom: createdRoom });
    const fakeUseCases = new RoomUseCases(fakePort);
    assert.deepEqual(await fakeUseCases.createRoom("Ana"), createdRoom);
    assert.deepEqual(fakePort.calls, [{ operation: "createRoom", arguments: ["Ana"] }]);

    requests.length = 0;
    const httpPort = new HttpRoomServiceAdapter({ baseUrl });
    const httpUseCases = new RoomUseCases(httpPort);
    assert.deepEqual(await httpUseCases.createRoom("Ana"), createdRoom);
    assert.deepEqual(requests, [{
        method: "POST",
        url: "/api/rooms",
        authorization: undefined,
        body: { alias: "Ana" },
    }]);
});

test("the fake port completes use cases without invoking fetch", async () => {
    let fetchCalls = 0;
    const originalFetch = globalThis.fetch;
    globalThis.fetch = () => {
        fetchCalls++;
        throw new Error("The fake port must not use the network");
    };
    try {
        const fakePort = new FakeRoomServicePort({ createRoom: createdRoom });
        const useCases = new RoomUseCases(fakePort);
        assert.deepEqual(await useCases.createRoom("Ana"), createdRoom);
        assert.equal(fetchCalls, 0);
    } finally {
        globalThis.fetch = originalFetch;
    }
});

test("HTTP adapter invokes the fetch implementation with the global receiver", async () => {
    let receiver;
    const adapter = new HttpRoomServiceAdapter({
        fetchImplementation: function fetchImplementation() {
            receiver = this;
            return Promise.resolve(new Response("[]", {
                status: 200,
                headers: { "Content-Type": "application/json" },
            }));
        },
    });

    await adapter.listOpenRooms();
    assert.equal(receiver, globalThis);
});

test("HTTP adapter sends player sessions only in Authorization and exposes stable API errors", async () => {
    const move = { from: "e2", to: "e4", promotion: null };
    const httpPort = new HttpRoomServiceAdapter({ baseUrl });
    requests.length = 0;

    const response = await httpPort.playMove("ABC123", "private-session", move);
    assert.deepEqual(response, createdRoom);
    assert.deepEqual(requests, [{
        method: "POST",
        url: "/api/rooms/ABC123/moves",
        authorization: "Bearer private-session",
        body: move,
    }]);

    const failingPort = new HttpRoomServiceAdapter({
        baseUrl,
        fetchImplementation: async () => new Response(
            JSON.stringify({ code: "invalid_session", message: "La sesión no es válida." }),
            { status: 403, headers: { "Content-Type": "application/json" } },
        ),
    });
    await assert.rejects(
        () => failingPort.getRoomState("ABC123", "private-session"),
        (error) => {
            assert.ok(error instanceof RoomServiceError);
            assert.equal(error.status, 403);
            assert.equal(error.code, "invalid_session");
            assert.equal(error.message, "La sesión no es válida.");
            assert.equal(error.message.includes("private-session"), false);
            return true;
        },
    );
});

test("HTTP adapter maps every port operation to its REST route and payload", async () => {
    const httpPort = new HttpRoomServiceAdapter({ baseUrl });
    const useCases = new RoomUseCases(httpPort);
    requests.length = 0;

    await useCases.listOpenRooms();
    await useCases.joinRoom("ABC123", "Black");
    await useCases.getRoomState("ABC123", "session-state");
    await useCases.offerDraw("ABC123", "session-offer");
    await useCases.respondToDrawOffer("ABC123", "session-response", "ACCEPT");
    await useCases.heartbeat("ABC123", "session-heartbeat");
    await useCases.getGameHistory("game-1", "session-history");
    await useCases.getLegalMoves("ABC123", "session-moves", "e2");
    await useCases.getGameHistoryByRoom("ABC123");

    assert.deepEqual(requests.map(({ method, url, authorization, body }) => ({
        method,
        url,
        authorization: authorization ?? null,
        body,
    })), [
        { method: "GET", url: "/api/rooms", authorization: null, body: null },
        {
            method: "POST",
            url: "/api/rooms/ABC123/join",
            authorization: null,
            body: { alias: "Black" },
        },
        {
            method: "GET",
            url: "/api/rooms/ABC123",
            authorization: "Bearer session-state",
            body: null,
        },
        {
            method: "POST",
            url: "/api/rooms/ABC123/draw-offers",
            authorization: "Bearer session-offer",
            body: null,
        },
        {
            method: "POST",
            url: "/api/rooms/ABC123/draw-offers/response",
            authorization: "Bearer session-response",
            body: { response: "ACCEPT" },
        },
        {
            method: "POST",
            url: "/api/rooms/ABC123/heartbeat",
            authorization: "Bearer session-heartbeat",
            body: null,
        },
        {
            method: "GET",
            url: "/api/games/game-1/history",
            authorization: "Bearer session-history",
            body: null,
        },
        { method: "GET", url: "/api/rooms/ABC123/legal-moves?from=e2", authorization: "Bearer session-moves", body: null },
        { method: "GET", url: "/api/games/by-room/ABC123/history", authorization: null, body: null },
    ]);
});

test("RoomUseCases accepts structural test doubles and rejects incomplete ports", () => {
    const operations = Object.fromEntries([
        "createRoom",
        "listOpenRooms",
        "joinRoom",
        "getRoomState",
        "playMove",
        "offerDraw",
        "respondToDrawOffer",
        "heartbeat",
        "getGameHistory",
        "getLegalMoves",
        "getGameHistoryByRoom",
    ].map((operation) => [operation, async () => null]));

    assert.ok(new RoomUseCases(operations));
    assert.throws(() => new RoomUseCases({}), TypeError);
});
