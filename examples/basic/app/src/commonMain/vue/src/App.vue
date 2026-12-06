<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref } from "vue";
import { tri } from "./tri/generated";
import type {
  AppEvent,
  Envelope,
  Greeting,
  NamedRecord,
  Page,
  Profile_Settings,
  SystemStats,
  User,
  DeepTypes,
  Outcome,
  StringRecord,
  TreeNode,
} from "./tri/generated";

const platform = tri.platform;
const greeting = ref<Greeting | null>(null);
const stats = ref<SystemStats | null>(null);
const tick = ref(0);
const ack = ref("");
const error = ref("");
const busy = ref(false);
const user = ref<User | null>(null);
const page = ref<Page<User> | null>(null);
const event = ref<AppEvent | null>(null);
const record = ref<NamedRecord | null>(null);
const settings = ref<Profile_Settings | null>(null);
const pair = ref<{ first: string; second: User } | null>(null);
const envelope = ref<Envelope<User[]> | null>(null);
const usersById = ref<Record<string, User | null>>({});
const jsonText = ref("");
const valueId = ref("");
const aliasedPage = ref<Page<User> | null>(null);
const maybeName = ref<string | null>(null);
const genericRecord = ref<StringRecord | null>(null);
const deepTypes = ref<DeepTypes | null>(null);
const genericPage = ref<Page<User[]> | null>(null);
const tree = ref<TreeNode | null>(null);
const outcome = ref<Outcome<User> | null>(null);
const outcomeText = computed(() => {
  if (!outcome.value) return "";
  return outcome.value.type === "ok"
    ? "ok:" + outcome.value.value.name + "@" + outcome.value.requestId
    : "failure:" + outcome.value.message + "@" + outcome.value.requestId;
});
const eventText = computed(() => (event.value ? JSON.stringify(event.value) : ""));
const envelopeMetaCount = computed(() =>
  envelope.value ? Object.keys(envelope.value.meta).length : 0,
);
const mapKeyCount = computed(() => Object.keys(usersById.value).length);
const missingIsNull = computed(() => usersById.value["missing"] === null);

let unsubscribeTick: (() => void) | null = null;
let unsubscribeAck: (() => void) | null = null;

onMounted(async () => {
  unsubscribeTick = tri.listen("tick", (payload) => {
    tick.value = Number(payload);
  });
  unsubscribeAck = tri.listen("vue-ack", (payload) => {
    ack.value = String(payload);
  });

  try {
    greeting.value = await tri.app.hello("Vue");
    stats.value = await tri.app.stats();
    user.value = await tri.app.user();
    page.value = await tri.app.userPage();
    event.value = await tri.app.event();
    record.value = await tri.app.record();
    settings.value = await tri.app.settings();
    pair.value = await tri.app.pair();
    envelope.value = await tri.app.userEnvelope();
    usersById.value = await tri.app.usersById();
    jsonText.value = JSON.stringify(await tri.app.json());
    valueId.value = await tri.app.userId();
    aliasedPage.value = await tri.app.aliasedPage();
    maybeName.value = await tri.app.maybeName();
    genericRecord.value = await tri.app.genericRecord();
    deepTypes.value = await tri.app.deep();
    genericPage.value = await tri.app.genericPage();
    tree.value = await tri.app.tree();
    outcome.value = await tri.app.outcome();
    tri.emit("from-vue", {
      message:
        "mounted: user=" + user.value.name +
        ", page=" + page.value.items.length +
        ", event=" + event.value.type +
        ", record=" + record.value.id + "/" + record.value.name +
        ", settings=" + settings.value.theme +
        ", pair=" + pair.value.first +
        ", envelope=" + envelope.value.data.length +
        ", map=" + Object.keys(usersById.value).length +
        ", json=" + jsonText.value +
        ", id=" + valueId.value +
        ", alias=" + aliasedPage.value.next +
        ", maybe=" + maybeName.value +
        ", generic=" + genericRecord.value.value +
        ", deep=" + deepTypes.value.events[0].type + "/" + deepTypes.value.tags.length +
        ", genericPage=" + genericPage.value.items[0].length +
        ", tree=" + tree.value.children.length +
        ", outcome=" + outcomeText.value,
    });
  } catch (cause) {
    error.value = String(cause);
  }
});

onUnmounted(() => {
  unsubscribeTick?.();
  unsubscribeAck?.();
});

function sendEvent() {
  tri.emit("from-vue", { message: "hello from Vue" });
}

async function requestFailure() {
  busy.value = true;
  error.value = "";
  try {
    await tri.app.fail();
  } catch (cause) {
    const failure = cause as { code?: string; message?: string };
    error.value = `${failure.code ?? "UNKNOWN"}: ${failure.message ?? cause}`;
  } finally {
    busy.value = false;
  }
}
</script>

<template>
  <main>
    <p class="eyebrow">Tri runtime · {{ platform }}</p>
    <h1>Kotlin <span>↔</span> Vue</h1>

    <section class="cards">
      <article>
        <h2>Typed RPC</h2>
        <p v-if="greeting">{{ greeting.message }}</p>
        <p v-else class="muted">Calling Kotlin…</p>
        <p v-if="stats" class="muted">
          {{ stats.platform }} · {{ stats.processors }} CPUs
        </p>
      </article>

      <article>
        <h2>Events</h2>
        <p>Tick from Kotlin: <strong>{{ tick }}</strong></p>
        <p v-if="ack" class="muted">{{ ack }}</p>
        <p v-else class="muted">Send an event to Kotlin and listen for the ack.</p>
      </article>

      <article>
        <h2>Generated types</h2>
        <p v-if="user">{{ user.name }} · {{ user.id }} · {{ user.roles.join(", ") }}</p>
        <p v-if="page">Page&lt;User&gt;: {{ page.items.length }} item(s)</p>
        <p v-if="event">Sealed: {{ event.type }} · {{ eventText }}</p>
        <p v-if="record">Inherited: {{ record.id }} / {{ record.name }}</p>
        <p v-if="settings">Nested: {{ settings.theme }} / compact={{ settings.compact }}</p>
        <p v-if="pair">Pair: {{ pair.first }} → {{ pair.second.name }}</p>
        <p v-if="envelope">Envelope: {{ envelope.data.length }} · {{ envelopeMetaCount }} meta</p>
        <p v-if="usersById">Map: {{ mapKeyCount }} key(s), missing={{ missingIsNull }}</p>
        <p v-if="jsonText">JSON: {{ jsonText }}</p>
        <p v-if="valueId">Value class: {{ valueId }}</p>
        <p v-if="aliasedPage">Alias: {{ aliasedPage.next }}</p>
        <p v-if="maybeName === null">Alias nullable: null</p>
        <p v-if="genericRecord">Generic base: {{ genericRecord.value }} / {{ genericRecord.name }}</p>
        <p v-if="deepTypes">Deep: {{ deepTypes.events.length }} event(s), {{ deepTypes.tags.length }} tag(s)</p>
        <p v-if="genericPage">Generic alias: {{ genericPage.items[0]?.length }} user(s)</p>
        <p v-if="tree">Recursive: {{ tree.name }} → {{ tree.children[0]?.name }}</p>
        <p v-if="outcome">Generic sealed: {{ outcomeText }}</p>
      </article>

      <article>
        <h2>Errors</h2>
        <p v-if="error" class="error">{{ error }}</p>
        <p v-else class="muted">No error yet.</p>
      </article>
    </section>

    <div class="actions">
      <button @click="sendEvent">Emit from Vue</button>
      <button class="secondary" :disabled="busy" @click="requestFailure">
        Throw in Kotlin
      </button>
    </div>
  </main>
</template>
