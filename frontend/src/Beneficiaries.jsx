import { useState } from "react";
import { api, waitForProjection } from "./api.js";
import {
  Empty,
  Field,
  Icon,
  Modal,
  Notice,
  ResourceNotice,
  Search,
  fullName,
  personLabel,
} from "./ui.jsx";

export default function Beneficiaries({ resource, onTransfer }) {
  const [search, setSearch] = useState("");
  const [creating, setCreating] = useState(false);
  const [selected, setSelected] = useState(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  const rows = (resource.data || []).filter((item) =>
    `${fullName(item)} ${item.rib} ${item.id}`
      .toLocaleLowerCase()
      .includes(search.toLocaleLowerCase()),
  );

  async function create(event) {
    event.preventDefault();
    if (busy) return;
    setBusy(true);
    setError("");
    setNotice("");
    const body = Object.fromEntries(new FormData(event.currentTarget));
    body.firstName = body.firstName.trim();
    body.lastName = body.lastName.trim();
    try {
      const { id } = await api("/beneficiaries", { method: "POST", body });
      const visible = await waitForProjection(`/beneficiaries/${id}`);
      setNotice(
        visible
          ? "Bénéficiaire créé. Vous pouvez maintenant préparer un virement."
          : `Création acceptée (${id}). La liste est en cours de mise à jour. Actualisez sans recréer le bénéficiaire.`,
      );
      setCreating(false);
      await resource.refresh();
    } catch (failure) {
      setError(failure.message);
    } finally {
      setBusy(false);
    }
  }

  return (
    <>
      <div className="page-title">
        <div>
          <span className="eyebrow">VOTRE RÉPERTOIRE</span>
          <h1>Bénéficiaires</h1>
          <p>Les personnes et entreprises à qui vous envoyez des fonds.</p>
        </div>
        <button
          className="primary"
          onClick={() => {
            setError("");
            setCreating(true);
          }}
        >
          <Icon name="plus" />
          Ajouter un bénéficiaire
        </button>
      </div>
      <Notice kind="success">{notice}</Notice>
      <ResourceNotice resource={resource} label="Bénéficiaires" />
      <section className="panel">
        <div className="toolbar">
          <Search
            value={search}
            onChange={setSearch}
            placeholder="Rechercher un nom, un RIB ou un identifiant"
          />
          <button
            className="secondary"
            onClick={resource.refresh}
            disabled={resource.loading}
          >
            <Icon name="refresh" />
            Actualiser
          </button>
        </div>
        {rows.length ? (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Bénéficiaire</th>
                  <th>Type</th>
                  <th>RIB</th>
                  <th>
                    <span className="sr-only">Actions</span>
                  </th>
                </tr>
              </thead>
              <tbody>
                {rows.map((item) => (
                  <tr key={item.id}>
                    <td>
                      <div className="person">
                        <span className="avatar">
                          {item.firstName[0]}
                          {item.lastName[0]}
                        </span>
                        <div>
                          <strong>{fullName(item)}</strong>
                          <small>{item.id.slice(0, 8)}</small>
                        </div>
                      </div>
                    </td>
                    <td>{personLabel(item.personType)}</td>
                    <td className="mono">{item.rib}</td>
                    <td>
                      <button
                        className="text-button"
                        aria-label={`Détails de ${fullName(item)}`}
                        onClick={() => setSelected(item)}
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
              title={search ? "Aucun résultat" : "Votre répertoire est vide"}
            >
              {search
                ? "Essayez un autre nom ou un autre RIB."
                : "Ajoutez votre premier bénéficiaire pour préparer un virement."}
            </Empty>
          )
        )}
        <div className="table-footer">
          {rows.length} bénéficiaire{rows.length !== 1 ? "s" : ""} affiché
          {rows.length !== 1 ? "s" : ""}
        </div>
      </section>
      {creating && (
        <Modal
          title="Ajouter un bénéficiaire"
          busy={busy}
          onClose={() => setCreating(false)}
        >
          <form onSubmit={create}>
            <p className="muted">Tous les champs sont obligatoires.</p>
            <Notice kind="error">{error}</Notice>
            <div className="form-grid">
              <Field label="Prénom">
                <input
                  name="firstName"
                  required
                  maxLength="100"
                  pattern=".*\S.*"
                  autoComplete="given-name"
                />
              </Field>
              <Field label="Nom">
                <input
                  name="lastName"
                  required
                  maxLength="100"
                  pattern=".*\S.*"
                  autoComplete="family-name"
                />
              </Field>
            </div>
            <Field
              label="RIB"
              hint="24 chiffres, sans espace. Les zéros initiaux sont conservés."
            >
              <input
                name="rib"
                required
                inputMode="numeric"
                pattern="[0-9]{24}"
                maxLength="24"
                placeholder="123456789012345678901234"
              />
            </Field>
            <Field label="Type de personne">
              <select name="personType">
                <option value="PHYSICAL">Personne physique</option>
                <option value="LEGAL">Personne morale</option>
              </select>
            </Field>
            <div className="form-actions">
              <button
                type="button"
                className="secondary"
                onClick={() => setCreating(false)}
                disabled={busy}
              >
                Annuler
              </button>
              <button className="primary" disabled={busy}>
                {busy ? "Enregistrement…" : "Enregistrer le bénéficiaire"}
              </button>
            </div>
          </form>
        </Modal>
      )}
      {selected && (
        <Modal title={fullName(selected)} onClose={() => setSelected(null)}>
          <dl className="details">
            <dt>Identifiant</dt>
            <dd className="mono">{selected.id}</dd>
            <dt>RIB</dt>
            <dd className="mono">{selected.rib}</dd>
            <dt>Type</dt>
            <dd>{personLabel(selected.personType)}</dd>
          </dl>
          <div className="form-actions">
            <button
              className="primary"
              onClick={() => {
                onTransfer(selected.id);
                setSelected(null);
              }}
            >
              Préparer un virement <Icon name="arrow" />
            </button>
          </div>
        </Modal>
      )}
    </>
  );
}
