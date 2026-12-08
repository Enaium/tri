/*
 * Copyright (c) 2026 Enaium
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */

package cn.enaium.tri

/**
 * JavaScript bootstrap installed by every platform adapter before the page loads.
 *
 * It defines the transport-independent `window.tri` client and the native receive hook. The
 * native side detects the platform transport at call time, so installation order between
 * `WebMessageListener`/`WKScriptMessageHandler` and this script does not matter.
 */
internal object TriBootstrap {
    fun script(): String = SCRIPT

    private val SCRIPT: String = """
        (function () {
          "use strict";

          if (window.__tri && window.__tri.__installed) {
            try { window.__tri.__send({ v: 1, type: "ready" }); } catch (error) { /* native not ready */ }
            return;
          }

          var pending = new Map();
          var listeners = new Map();
          var nextId = 0;
          var timeoutMs = 30000;

          function platform() {
            if (window.saucer && window.saucer.internal &&
                typeof window.saucer.internal.message === "function") {
              return "desktop";
            }
            if (window.triHost && typeof window.triHost.postMessage === "function") {
              return "android";
            }
            if (window.webkit && window.webkit.messageHandlers &&
                window.webkit.messageHandlers.tri) {
              return "ios";
            }
            return "unknown";
          }

          function transport(message) {
            if (window.saucer && window.saucer.internal &&
                typeof window.saucer.internal.message === "function") {
              return window.saucer.internal.message(message);
            }
            if (window.triHost && typeof window.triHost.postMessage === "function") {
              return window.triHost.postMessage(message);
            }
            if (window.webkit && window.webkit.messageHandlers &&
                window.webkit.messageHandlers.tri) {
              return window.webkit.messageHandlers.tri.postMessage(message);
            }
            throw new Error("tri: no native bridge available");
          }

          function send(message) {
            return transport(JSON.stringify(message));
          }

          function invoke(method, args) {
            if (typeof method !== "string" || method.length === 0) {
              return Promise.reject(new TypeError("tri.invoke expects a method name"));
            }
            var values = args === undefined ? [] : args;
            if (!Array.isArray(values)) {
              return Promise.reject(new TypeError("tri.invoke expects an argument array"));
            }

            var id = "js-" + (++nextId);
            return new Promise(function (resolve, reject) {
              var timer = window.setTimeout(function () {
                pending.delete(id);
                reject(new Error("tri: request '" + method + "' timed out after " + timeoutMs + "ms"));
              }, timeoutMs);

              pending.set(id, { resolve: resolve, reject: reject, timer: timer });

              try {
                send({
                  v: 1,
                  type: "invoke",
                  id: id,
                  method: method,
                  args: values
                });
              } catch (error) {
                window.clearTimeout(timer);
                pending.delete(id);
                reject(error);
              }
            });
          }

          function receive(raw) {
            var message = raw;
            if (typeof message === "string") {
              try {
                message = JSON.parse(message);
              } catch (error) {
                return;
              }
            }
            if (!message || typeof message !== "object") return;

            if (message.type === "result" || message.type === "error") {
              var request = pending.get(message.id);
              if (!request) return;
              pending.delete(message.id);
              window.clearTimeout(request.timer);

              if (message.type === "error") {
                var detail = message.error || {};
                var failure = new Error(detail.message || "tri: invoke failed");
                failure.code = detail.code || "UNKNOWN";
                failure.data = detail.data;
                request.reject(failure);
              } else {
                request.resolve(message.result === undefined ? null : message.result);
              }
              return;
            }

            if (message.type === "event") {
              var handlers = listeners.get(message.event);
              if (!handlers) return;
              handlers.slice().forEach(function (handler) {
                try {
                  handler(message.payload === undefined ? null : message.payload);
                } catch (error) {
                  if (window.console) window.console.error(error);
                }
              });
            }
          }

          function addListener(event, handler, once) {
            if (typeof event !== "string" || typeof handler !== "function") {
              throw new TypeError("tri.listen expects an event name and a function");
            }

            function remove() {
              var current = listeners.get(event) || [];
              current = current.filter(function (candidate) { return candidate !== wrapped; });
              if (current.length === 0) listeners.delete(event);
              else listeners.set(event, current);
            }

            var wrapped = function (payload) {
              if (once) remove();
              handler(payload);
            };

            var current = listeners.get(event) || [];
            current.push(wrapped);
            listeners.set(event, current);
            return remove;
          }

          function emit(event, payload) {
            if (typeof event !== "string" || event.length === 0) {
              throw new TypeError("tri.emit expects an event name");
            }
            send({
              v: 1,
              type: "emit",
              event: event,
              payload: payload === undefined ? null : payload
            });
          }

          function getInsets() {
            return invoke("system.getInsets");
          }

          function onInsetsChange(handler) {
            return addListener("tri:insets", handler, false);
          }

          function setDefaultTimeout(milliseconds) {
            if (typeof milliseconds !== "number" || milliseconds <= 0) {
              throw new TypeError("tri.setDefaultTimeout expects a positive number");
            }
            timeoutMs = milliseconds;
          }

          window.__tri = {
            __installed: true,
            __receive: receive,
            __send: send
          };

          window.tri = {
            invoke: invoke,
            emit: emit,
            listen: function (event, handler) { return addListener(event, handler, false); },
            once: function (event, handler) { return addListener(event, handler, true); },
            setDefaultTimeout: setDefaultTimeout,
            system: {
              getInsets: getInsets,
              onInsetsChange: onInsetsChange
            }
          };

          Object.defineProperty(window.tri, "platform", {
            enumerable: true,
            get: function () { return platform(); }
          });

          var attempts = 0;
          function announceReady() {
            try {
              send({ v: 1, type: "ready" });
            } catch (error) {
              if (++attempts < 200) window.setTimeout(announceReady, 25);
            }
          }
          announceReady();
        })();
    """.trimIndent()
}
