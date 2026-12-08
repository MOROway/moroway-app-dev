"use strict";
import { APP_DATA } from "./app_data.js";

//HANDLE OBJECTS
export function copyJSObject<T>(object: T): T {
    try {
        return structuredClone(object);
    } catch (error) {
        if (APP_DATA.debug) {
            console.error(error);
        }
        return JSON.parse(JSON.stringify(object));
    }
}
export function deepFreeze(object: any) {
    if (typeof object == "object" && object !== null) {
        Object.keys(object).forEach(function (key) {
            if (typeof object[key] == "object" && object !== null) {
                deepFreeze(object[key]);
            }
        });
        Object.freeze(object);
    }
}
