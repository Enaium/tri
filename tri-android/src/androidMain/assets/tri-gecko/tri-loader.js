(function () {
  "use strict";

  var port = browser.runtime.connectNative("tri");
  var queryEntry = new URLSearchParams(window.location.search).get("entry");
  var bootstrap = null;
  var html = null;
  var written = false;

  function maybeWrite() {
    if (written || bootstrap === null || html === null) return;
    written = true;

    // A JSON script block is inert and survives document.write. tri-host.js evaluates it
    // synchronously before the deferred application module scripts run, so window.tri exists
    // when the frontend starts.
    var data = JSON.stringify(bootstrap).replace(/</g, "\\u003c");
    var injected = '<script type="application/json" id="tri-bootstrap">' + data +
      '<\/script><script src="tri-host.js"><\/script>';
    if (/<head[^>]*>/i.test(html)) {
      html = html.replace(/<head([^>]*)>/i, "<head$1>" + injected);
    } else {
      html = injected + html;
    }

    port.disconnect();
    document.open();
    document.write(html);
    document.close();
  }

  port.onMessage.addListener(function (message) {
    if (!message || message.type !== "bootstrap" || bootstrap !== null) return;
    bootstrap = message.script || "";
    maybeWrite();
  });

  fetch(queryEntry || "index.html", { cache: "no-store" })
    .then(function (response) {
      if (!response.ok) throw new Error("tri: cannot load " + (queryEntry || "index.html"));
      return response.text();
    })
    .then(function (text) {
      html = text;
      maybeWrite();
    })
    .catch(function (error) {
      document.body.textContent = error.message;
    });

  port.postMessage({ type: "ready" });
})();
