import { RoomPage } from "./application/RoomPage.js";
import { RoomUseCases } from "./application/RoomUseCases.js";
import { FakeRoomServicePort } from "./testing/FakeRoomServicePort.js";

const sessionStorageKey = "chess.fake.session";
let sessionId = sessionStorage.getItem(sessionStorageKey);
if (!sessionId) {
    sessionId = globalThis.crypto?.randomUUID?.() ?? `session-${Date.now()}`;
    sessionStorage.setItem(sessionStorageKey, sessionId);
}

const servicePort = new FakeRoomServicePort({
    storage: window.localStorage,
    sessionId,
});
const roomPage = new RoomPage(document.querySelector("main"), new RoomUseCases(servicePort));
await roomPage.start();
