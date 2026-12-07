import { useEffect, useState } from "react";
import { api, waitForProjection } from "./api.js";
import {
  Badge,
  Empty,
  Field,
  Icon,
  Modal,
  Notice,
  ResourceNotice,
  Search,
  date,
  fullName,
  money,
  statusLabels,
  typeLabel,
} from "./ui.jsx";

export default function Transfers({
  resource,
  beneficiaries,
  initialBeneficiary,
  clearInitial,
}) {
  const [search, setSearch] = useState("");
  const [filter, setFilter] = useState("ALL");
  const [creating, setCreating] = useState(Boolean(initialBeneficiary));
  const [selectedId, setSelectedId] = useState(null);
  const [confirmation, setConfirmation] = useState(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  const [awaiting, setAwaiting] = useState({});
  const contacts = beneficiaries.data || [];
  const contact = (id) => contacts.find((item) => item.id === id);
  const rows = [...(resource.data || [])].sort(
    (a, b) => new Date(b.date) - new Date(a.date),
  );
  const selected = rows.find((item) => item.id === selectedId);
  const filtered = rows.filter(
    (item) =>
      (filter === "ALL" || item.status === filter) &&
      `${item.description} ${fullName(contact(item.beneficiaryId))} ${item.id}`
        .toLocaleLowerCase()
        .includes(search.toLocaleLowerCase()),
  );
  useEffect(() => {
    setAwaiting((previous) =>
      Object.fromEntries(
        Object.entries(previous).filter(
          ([id, expected]) =>
            !resource.data?.some(
              (row) => row.id === id && row.status === expected,
            ),
        ),
      ),
    );
  }, [resource.data]);

  function closeCreate() {
    setCreating(false);
    clearInitial();
  }
  async function create(event) {
    event.preventDefault();
    if (busy) return;
    setBusy(true);
    setError("");
    setNotice("");
    const body = Object.fromEntries(new FormData(event.currentTarget));
    body.description = body.description.trim();
    // Le montant reste une chaîne décimale pour éviter une conversion flottante inutile.
    try {
      const { id } = await api("/transfers", { method: "POST", body });
      const visible = await waitForProjection(`/transfers/${id}`);
      setNotice(
        visible
          ? "Virement créé avec le statut « En attente »."
          : `Création acceptée (${id}). Actualisez pour voir le virement ; ne le créez pas une seconde fois.`,
      );
      closeCreate();
      await resource.refresh();
    } catch (failure) {
      setError(failure.message);
    } finally {
      setBusy(false);
    }
  }
  async function changeStatus() {
    if (busy) return;
    const { id, status } = confirmation;
    setBusy(true);
    setError("");
    setNotice("");
    try {
      await api(`/transfers/${id}/status`, {
        method: "PATCH",
        body: { status },
      });
      setAwaiting((previous) => ({ ...previous, [id]: status }));
      const visible = await waitForProjection(
        `/transfers/${id}`,
        (value) => value.status === status,
      );
      setNotice(
        visible
          ? `Virement ${statusLabels[status].toLocaleLowerCase()}.`
          : "Changement accepté. La liste est en cours de mise à jour ; actualisez dans quelques instants.",
      );
      setConfirmation(null);
      await resource.refresh();
    } catch (failure) {
      setError(failure.message);
      await resource.refresh();
    } finally {
      setBusy(false);
    }
  }

  return (
    <>
      <div className="page-title">
        <div>
          <span className="eyebrow">VOS OPÉRATIONS</span>
          <h1>Virements</h1>
          <p>Préparez vos virements et suivez chaque opération.</p>
        </div>
        <button
          className="primary"
          onClick={() => {
            setError("");
            setCreating(true);
          }}
          disabled={!contacts.length || Boolean(beneficiaries.error)}
        >
          <Icon name="plus" />
          Nouveau virement
        </button>
      </div>
      {!contacts.length && !beneficiaries.loading && !beneficiaries.error && (
        <Notice>Ajoutez d’abord un bénéficiaire pour créer un virement.</Notice>
      )}
      <Notice kind="success">{notice}</Notice>
      <ResourceNotice resource={resource} label="Virements" />
      <Notice kind="error">
        {beneficiaries.error &&
          `Liste des bénéficiaires indisponible : ${beneficiaries.error}`}
      </Notice>
      <section className="panel">
        <div className="toolbar">
          <Search
            value={search}
            onChange={setSearch}
            placeholder="Rechercher un virement ou un bénéficiaire"
          />
          <select
            aria-label="Filtrer par statut"
            value={filter}
            onChange={(e) => setFilter(e.target.value)}
          >
            <option value="ALL">Tous les statuts</option>
            {Object.entries(statusLabels).map(([key, label]) => (
              <option key={key} value={key}>
                {label}
              </option>
            ))}
          </select>
          <button
            className="secondary"
            disabled={resource.loading || beneficiaries.loading}
            onClick={() => {
              resource.refresh();
              beneficiaries.refresh();
            }}
          >
            <Icon name="refresh" />
            Actualiser
          </button>
        </div>
        {filtered.length ? (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Virement</th>
                  <th>Montant</th>
                  <th>Type</th>
                  <th>Statut</th>
                  <th>
                    <span className="sr-only">Actions</span>
                  </th>
                </tr>
              </thead>
              <tbody>
                {filtered.map((item) => (
                  <tr key={item.id}>
                    <td>
                      <strong>{fullName(contact(item.beneficiaryId))}</strong>
                      <small>{item.description}</small>
                      <small>{date(item.date)}</small>
                    </td>
                    <td className="amount">{money(item.amount)}</td>
                    <td>{typeLabel(item.type)}</td>
                    <td>
                      <Badge status={item.status} />
                      {awaiting[item.id] && (
                        <small>Mise à jour en cours…</small>
                      )}
                    </td>
                    <td>
                      <button
                        className="text-button"
                        aria-label={`Détails du virement ${item.description}`}
                        onClick={() => {
                          setError("");
                          setSelectedId(item.id);
                        }}
                      >
                        Détails <Icon name="arrow" />
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        ) : (
          !resource.loading &&
          !resource.error && (
            <Empty
              title={
                search || filter !== "ALL"
                  ? "Aucun résultat"
                  : "Aucun virement pour le moment"
              }
            >
              {search || filter !== "ALL"
                ? "Modifiez la recherche ou le filtre de statut."
                : "Votre première opération apparaîtra ici."}
            </Empty>
          )
        )}
        <div className="table-footer">
          {filtered.length} opération{filtered.length !== 1 ? "s" : ""} affichée
          {filtered.length !== 1 ? "s" : ""} · Montants en dirhams
        </div>
      </section>
      {creating && (
        <Modal title="Nouveau virement" busy={busy} onClose={closeCreate}>
          <form onSubmit={create}>
            <Notice kind="error">{error}</Notice>
            <Field label="Bénéficiaire">
              <select
                name="beneficiaryId"
                required
                defaultValue={initialBeneficiary || ""}
              >
                <option value="" disabled>
                  Choisir un bénéficiaire
                </option>
                {contacts.map((item) => (
                  <option value={item.id} key={item.id}>
                    {fullName(item)} · {item.rib.slice(-4)}
                  </option>
                ))}
              </select>
            </Field>
            <Field
              label="RIB du compte source"
              hint="24 chiffres. Solde simulé : 10 000 DH ; un RIB composé de zéros simule un solde nul."
            >
              <input
                name="sourceRib"
                required
                pattern="[0-9]{24}"
                inputMode="numeric"
                maxLength="24"
                placeholder="123456789012345678901234"
              />
            </Field>
            <div className="form-grid">
              <Field label="Montant (DH)" hint="De 100,01 à 10 000 DH.">
                <input
                  name="amount"
                  type="number"
                  required
                  min="100.01"
                  max="10000"
                  step="0.01"
                  inputMode="decimal"
                  placeholder="150,00"
                />
              </Field>
              <Field label="Type de virement">
                <select name="type">
                  <option value="NORMAL">Normal</option>
                  <option value="INSTANT">Instantané</option>
                </select>
              </Field>
            </div>
            <Field label="Description">
              <textarea
                name="description"
                required
                maxLength="500"
                rows="3"
                placeholder="Ex. Remboursement de frais"
              />
            </Field>
            <p className="muted">
              Le virement sera créé en attente. Aucun débit réel n’est effectué.
            </p>
            <div className="form-actions">
              <button
                className="secondary"
                type="button"
                onClick={closeCreate}
                disabled={busy}
              >
                Annuler
              </button>
              <button className="primary" disabled={busy || !contacts.length}>
                {busy ? "Enregistrement…" : "Créer le virement"}
              </button>
            </div>
          </form>
        </Modal>
      )}
      {selected && !confirmation && (
        <Modal title="Détail du virement" onClose={() => setSelectedId(null)}>
          <div className="detail-amount">
            {money(selected.amount)} <Badge status={selected.status} />
          </div>
          <dl className="details">
            <dt>Bénéficiaire</dt>
            <dd>{fullName(contact(selected.beneficiaryId))}</dd>
            <dt>Identifiant du bénéficiaire</dt>
            <dd className="mono">{selected.beneficiaryId}</dd>
            <dt>RIB source</dt>
            <dd className="mono">{selected.sourceRib}</dd>
            <dt>Description</dt>
            <dd>{selected.description}</dd>
            <dt>Date</dt>
            <dd>{date(selected.date)}</dd>
            <dt>Type</dt>
            <dd>{typeLabel(selected.type)}</dd>
            <dt>Identifiant du virement</dt>
            <dd className="mono">{selected.id}</dd>
          </dl>
          {selected.status === "PENDING" && !awaiting[selected.id] ? (
            <div className="form-actions wrap">
              {[
                ["EXECUTED", "Exécuter"],
                ["REJECTED", "Rejeter"],
                ["CANCELED", "Annuler le virement"],
              ].map(([status, label]) => (
                <button
                  key={status}
                  className={status === "EXECUTED" ? "primary" : "secondary"}
                  onClick={() => {
                    setError("");
                    setConfirmation({ id: selected.id, status, label });
                  }}
                >
                  {label}
                </button>
              ))}
            </div>
          ) : (
            <Notice>
              {awaiting[selected.id]
                ? "Changement accepté, mise à jour de la liste en cours."
                : "Cet état est définitif. Aucune autre transition n’est autorisée."}
            </Notice>
          )}
        </Modal>
      )}
      {confirmation && (
        <Modal
          title="Confirmer le changement"
          busy={busy}
          onClose={() => setConfirmation(null)}
        >
          <Notice kind="error">{error}</Notice>
          <p>
            Passer ce virement à l’état{" "}
            <strong>{statusLabels[confirmation.status]}</strong> ?
          </p>
          <p className="muted">
            Cet état sera définitif dans cette démonstration.
          </p>
          <div className="form-actions">
            <button
              className="secondary"
              onClick={() => setConfirmation(null)}
              disabled={busy}
            >
              Retour
            </button>
            <button className="primary" onClick={changeStatus} disabled={busy}>
              {busy ? "Traitement…" : "Confirmer"}
            </button>
          </div>
        </Modal>
      )}
    </>
  );
}
