import { useEffect, useRef, useState } from "react";
import { api } from "./api.js";
import { Field, Icon, Notice } from "./ui.jsx";

const suggestions = [
  "Quels sont les bénéficiaires enregistrés ?",
  "Liste les virements avec leur montant et leur statut.",
  "Quels virements sont encore en attente ?",
];

export default function Chat({ status, active }) {
  const [draft, setDraft] = useState("");
  const [messages, setMessages] = useState([]);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const end = useRef(null);
  const request = useRef(null);
  const input = useRef(null);
  const ready =
    status.data?.openAiConfigured && status.data?.tools?.length === 4;
  useEffect(() => () => request.current?.abort(), []);
  useEffect(() => {
    if (active && messages.length)
      end.current?.scrollIntoView({ block: "nearest" });
  }, [messages, busy, active]);

  async function send(event) {
    event.preventDefault();
    const message = draft.trim();
    if (!message || busy || !ready) return;
    const controller = new AbortController();
    request.current = controller;
    setMessages((previous) => [...previous, { role: "user", text: message }]);
    setDraft("");
    setError("");
    setBusy(true);
    try {
      const result = await api("/chat", {
        method: "POST",
        body: { message },
        timeout: 90000,
        signal: controller.signal,
      });
      setMessages((previous) => [
        ...previous,
        { role: "assistant", text: result.answer },
      ]);
    } catch (failure) {
      if (!controller.signal.aborted) {
        setError(failure.message);
        setDraft(message);
      }
    } finally {
      if (!controller.signal.aborted) {
        setBusy(false);
        input.current?.focus();
      }
    }
  }

  return (
    <>
      <div className="page-title">
        <div>
          <span className="eyebrow">UNE QUESTION SUR VOS OPÉRATIONS ?</span>
          <h1>Assistant bancaire</h1>
          <p>Consultez vos bénéficiaires et virements en langage naturel.</p>
        </div>
        <span className="readonly">
          <Icon name="chat" />
          Lecture seule
        </span>
      </div>
      <div className="chat-grid">
        <section className="panel chat-panel" aria-label="Conversation">
          <div className="chat-heading">
            <span className="assistant-icon">
              <Icon name="chat" />
            </span>
            <div>
              <strong>Votre assistant Atlas</strong>
              <small>Des réponses à partir de vos données</small>
            </div>
            <span className={`connection ${ready ? "ready" : ""}`}>
              {status.loading
                ? "Vérification…"
                : ready
                  ? "Configuré"
                  : "Indisponible"}
            </span>
          </div>
          <div
            className="messages"
            aria-live="polite"
            aria-relevant="additions text"
            aria-busy={busy}
          >
            {!messages.length && (
              <div className="chat-welcome">
                <span className="welcome-symbol">
                  <Icon name="chat" width="32" height="32" />
                </span>
                <h2>Comment puis-je vous aider ?</h2>
                <p>
                  Posez une question précise, ou choisissez un exemple pour
                  commencer.
                </p>
                <div className="suggestions">
                  {suggestions.map((text) => (
                    <button
                      className="suggestion"
                      key={text}
                      onClick={() => {
                        setDraft(text);
                        input.current?.focus();
                      }}
                    >
                      {text}
                      <Icon name="arrow" />
                    </button>
                  ))}
                </div>
              </div>
            )}
            {messages.map((message, index) => (
              <div key={index} className={`message ${message.role}`}>
                <small>
                  {message.role === "user" ? "Vous" : "Assistant Atlas"}
                </small>
                <div>{message.text}</div>
              </div>
            ))}
            {busy && (
              <p className="thinking" role="status">
                Consultation des données en cours…
              </p>
            )}
            <div ref={end} />
          </div>
          <form className="composer" onSubmit={send}>
            <Notice kind="error">{error}</Notice>
            <Field label="Votre question">
              <textarea
                ref={input}
                value={draft}
                onChange={(e) => setDraft(e.target.value)}
                placeholder="Ex. Quel est le statut de mon virement ?"
                maxLength="2000"
                rows="2"
                required
                disabled={busy}
              />
            </Field>
            <div className="composer-footer">
              <small>{draft.length}/2000 caractères</small>
              <button
                className="primary"
                disabled={busy || !draft.trim() || !ready}
              >
                {busy ? "En cours…" : "Envoyer"}
                <Icon name="arrow" />
              </button>
            </div>
          </form>
        </section>
        <aside className="chat-aside">
          <section className="panel info-card">
            <span className="eyebrow">BON À SAVOIR</span>
            <h2>Consulter, simplement.</h2>
            <ul>
              <li>Consulter les bénéficiaires.</li>
              <li>Retrouver un virement et son état.</li>
              <li>Lire les montants et descriptions.</li>
            </ul>
            <p>L’assistant ne peut ni créer ni modifier une opération.</p>
            <hr />
            <p>
              Chaque question est indépendante. Incluez l’identifiant si vous
              faites référence à une opération précise.
            </p>
            <p>
              Les listes sont limitées à 50 résultats. Une opération récente
              peut mettre un instant à apparaître.
            </p>
          </section>
          <section className="panel info-card">
            <h3>État de l’assistant</h3>
            <Notice kind="error">{status.error}</Notice>
            {status.data && (
              <dl className="connection-details">
                <dt>Clé OpenAI</dt>
                <dd>
                  {status.data.openAiConfigured ? "Configurée" : "Absente"}
                </dd>
                <dt>Outils de lecture</dt>
                <dd>{status.data.tools?.length || 0} / 4</dd>
              </dl>
            )}
            {status.data && !status.data.openAiConfigured && (
              <p>
                Configurez la clé sur le serveur et redémarrez le chatbot. Ne
                saisissez pas de clé dans cette interface.
              </p>
            )}
            <button
              className="secondary"
              disabled={status.loading}
              onClick={status.refresh}
            >
              <Icon name="refresh" />
              Vérifier la connexion
            </button>
            <small className="privacy-note">
              Vos questions et les données utiles à la réponse sont transmises
              au fournisseur OpenAI. L’historique affiché reste dans cet onglet
              et disparaît au rechargement.
            </small>
          </section>
        </aside>
      </div>
    </>
  );
}
