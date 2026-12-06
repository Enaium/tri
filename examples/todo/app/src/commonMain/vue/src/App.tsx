import { useMemo, useState, useEffect } from "react";
import type { FormEvent } from "react";
import { tri } from "./tri/generated";
import type { Todo } from "./tri/generated";

export default function App() {
  const [todos, setTodos] = useState<Todo[]>([]);
  const [title, setTitle] = useState("");
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);

  const remaining = useMemo(() => todos.filter((todo) => !todo.done).length, [todos]);

  async function reload() {
    try {
      setTodos(await tri.todo.list());
      setError("");
    } catch (cause) {
      setError(String(cause));
    }
  }

  useEffect(() => {
    void reload();
    return tri.listen("todos-changed", () => {
      void reload();
    });
  }, []);

  async function submit(event: FormEvent) {
    event.preventDefault();
    const value = title.trim();
    if (!value) return;

    setBusy(true);
    try {
      await tri.todo.add(value);
      setTitle("");
      await reload();
    } catch (cause) {
      setError(String(cause));
    } finally {
      setBusy(false);
    }
  }

  async function toggle(todo: Todo) {
    try {
      await tri.todo.toggle(todo.id);
      await reload();
    } catch (cause) {
      setError(String(cause));
    }
  }

  async function remove(todo: Todo) {
    try {
      await tri.todo.remove(todo.id);
      await reload();
    } catch (cause) {
      setError(String(cause));
    }
  }

  return (
    <main>
      <p className="eyebrow">Tri runtime · {tri.platform}</p>
      <header>
        <h1>Todo</h1>
        <p className="summary">
          {remaining} left · {todos.length} total
        </p>
      </header>

      <form onSubmit={submit}>
        <input
          value={title}
          onChange={(event) => setTitle(event.target.value)}
          placeholder="What needs to be done?"
          aria-label="Todo title"
        />
        <button type="submit" disabled={busy || title.trim().length === 0}>
          Add
        </button>
      </form>

      {error && <p className="error">{error}</p>}

      <ul className="todos">
        {todos.map((todo) => (
          <li key={todo.id} className={todo.done ? "done" : ""}>
            <label>
              <input
                type="checkbox"
                checked={todo.done}
                onChange={() => void toggle(todo)}
              />
              <span>{todo.title}</span>
            </label>
            <button className="remove" onClick={() => void remove(todo)} aria-label="Delete">
              ×
            </button>
          </li>
        ))}
      </ul>

      {todos.length === 0 && (
        <p className="empty">Nothing here yet. Add a todo to exercise the Kotlin RPC.</p>
      )}
    </main>
  );
}
