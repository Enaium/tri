(function () {
  "use strict";

  var port = browser.runtime.connectNative("tri");
  var installed = false;
  var pending = [];

  function run(script) {
    try {
      (0, eval)(script);
    } catch (error) {
      if (window.console) window.console.error(error);
    }
  }

  function install(script) {
    if (installed) return;
    installed = true;
    run(script || "");
    pending.forEach(run);
    pending = [];
  }

  window.triHost = {
    postMessage: function (message) {
      port.postMessage({ data: String(message) });
    }
  };

  port.onMessage.addListener(function (message) {
    if (!message) return;

    if (message.type === "bootstrap") {
      install(message.script || "");
      return;
    }

    if (message.type === "eval" && typeof message.script === "string") {
      if (installed) run(message.script);
      else pending.push(message.script);
    }
  });

  var embedded = document.getElementById("tri-bootstrap");
  if (embedded) {
    try {
      install(JSON.parse(embedded.textContent || ""));
    } catch (error) {
      if (window.console) window.console.error(error);
    }
  }

  port.postMessage({ type: "ready" });
})();
