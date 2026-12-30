import { RoomPage } from "./application/RoomPage.js";
import { RoomUseCases } from "./application/RoomUseCases.js";
import { HttpRoomServiceAdapter } from "./infrastructure/HttpRoomServiceAdapter.js";

const servicePort = new HttpRoomServiceAdapter();
const roomPage = new RoomPage(document.querySelector("main"), new RoomUseCases(servicePort));
await roomPage.start();
