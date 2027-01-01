// Replacement for the built-in `opencode.notifications` TUI plugin.
// Same attention logic, except "Session done" from a swarm worker session
// (created by /рой with agent `swarm-worker` or title starting with `[рой]`)
// does not play a sound. Other notifications and sounds are unchanged.

const SWARM_AGENT = "swarm-worker";
const SWARM_TITLE_PREFIX = "[рой]";

function isSwarm(session) {
  if (!session) return false;
  return (
    session.agent === SWARM_AGENT ||
    (typeof session.title === "string" && session.title.startsWith(SWARM_TITLE_PREFIX))
  );
}

export default {
  id: "swarm-silent",
  setup(context) {
    const started = new Set();
    const done = new Set();
    const forms = new Set();
    const permissions = new Set();

    const reset = (sessionID) => {
      started.delete(sessionID);
      done.delete(sessionID);
    };

    const notify = (sessionID, message, soundName, title) => {
      const session = sessionID ? context.data.session.get(sessionID) : undefined;
      const child = session?.parentID !== undefined;
      const silent = message === "Session done" && isSwarm(session);
      return context.attention.notify({
        title: title ?? session?.title,
        message,
        notification: child ? false : { when: "blurred" },
        sound: silent ? false : { name: soundName, when: "always" },
      });
    };

    const hasRunningChild = (sessionID) =>
      context.data.session
        .family(sessionID)
        .some(
          (id) =>
            id !== sessionID &&
            context.data.session.get(id)?.parentID === sessionID &&
            context.data.session.status(id) === "running",
        );

    const finish = (sessionID) => {
      if (done.has(sessionID)) return;
      done.add(sessionID);
      if (started.has(sessionID)) {
        started.delete(sessionID);
        return;
      }
      const session = context.data.session.get(sessionID);
      notify(sessionID, "Session done", session?.parentID ? "subagent_done" : "done");
    };

    const stops = [
      context.data.on("form.created", (event) => {
        if (forms.has(event.data.form.id)) return;
        forms.add(event.data.form.id);
        notify(event.data.form.sessionID, "Input needs response", "question", event.data.form.title);
      }),
      context.data.on("form.replied", (event) => forms.delete(event.data.id)),
      context.data.on("form.cancelled", (event) => forms.delete(event.data.id)),
      context.data.on("permission.asked", (event) => {
        if (permissions.has(event.data.id)) return;
        permissions.add(event.data.id);
        notify(event.data.sessionID, "Permission needs input", "permission");
      }),
      context.data.on("permission.replied", (event) => permissions.delete(event.data.requestID)),
      context.data.on("session.execution.started", (event) => reset(event.data.sessionID)),
      context.data.on("session.execution.succeeded", (event) => {
        if (
          !context.data.session.get(event.data.sessionID)?.parentID &&
          hasRunningChild(event.data.sessionID)
        ) {
          return;
        }
        finish(event.data.sessionID);
      }),
      context.data.on("session.execution.interrupted", (event) => finish(event.data.sessionID)),
      context.data.on("session.execution.failed", (event) => {
        const sessionID = event.data.sessionID;
        if (done.has(sessionID)) return;
        if (started.has(sessionID)) {
          finish(sessionID);
          return;
        }
        started.add(sessionID);
        const error = event.data.error;
        if (!["provider.free-limit", "provider.go-limit", "provider.go-access"].includes(error.type)) {
          notify(sessionID, error.message, "error");
        }
        context.ui.toast.show({
          sessionID,
          title: "Session failed",
          message: error.message,
          variant: "error",
        });
        finish(sessionID);
      }),
    ];

    return () => {
      stops.reverse().forEach((stop) => stop());
    };
  },
};
