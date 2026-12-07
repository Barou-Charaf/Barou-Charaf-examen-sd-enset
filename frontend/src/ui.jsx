import { cloneElement, useEffect, useId, useRef } from "react";

export const money = (value) =>
  new Intl.NumberFormat("fr-MA", { style: "currency", currency: "MAD" }).format(
    value,
  );
export const date = (value) =>
  new Intl.DateTimeFormat("fr-FR", {
    dateStyle: "medium",
    timeStyle: "short",
  }).format(new Date(value));
export const statusLabels = {
  PENDING: "En attente",
  EXECUTED: "Exécuté",
  REJECTED: "Rejeté",
  CANCELED: "Annulé",
};
export const personLabel = (value) =>
  value === "LEGAL" ? "Personne morale" : "Personne physique";
export const typeLabel = (value) =>
  value === "INSTANT" ? "Instantané" : "Normal";
export const fullName = (value) =>
  value ? `${value.firstName} ${value.lastName}` : "Bénéficiaire non chargé";

export function Icon({ name, ...props }) {
  const paths = {
    overview: (
      <>
        <rect x="3" y="3" width="7" height="7" rx="1" />
        <rect x="14" y="3" width="7" height="7" rx="1" />
        <rect x="3" y="14" width="7" height="7" rx="1" />
        <rect x="14" y="14" width="7" height="7" rx="1" />
      </>
    ),
    beneficiaries: (
      <>
        <circle cx="9" cy="8" r="3" />
        <path d="M3 21v-3a6 6 0 0 1 12 0v3M16 5a3 3 0 0 1 0 6M18 15a5 5 0 0 1 3 5" />
      </>
    ),
    transfers: (
      <>
        <path d="M4 7h16m-5-5 5 5-5 5M20 17H4m5-5-5 5 5 5" />
      </>
    ),
    chat: (
      <>
        <path d="M21 11a8 8 0 0 1-8 8H6l-4 3V11a9 9 0 0 1 19 0Z" />
        <path d="M7 10h10M7 14h6" />
      </>
    ),
    plus: <path d="M12 5v14M5 12h14" />,
    refresh: (
      <>
        <path d="M20 6v5h-5M4 18v-5h5" />
        <path d="M5 8a8 8 0 0 1 13-3l2 3M4 16l2 3a8 8 0 0 0 13-3" />
      </>
    ),
    arrow: <path d="M5 12h14m-6-6 6 6-6 6" />,
    search: (
      <>
        <circle cx="10" cy="10" r="6" />
        <path d="m15 15 6 6" />
      </>
    ),
    close: <path d="m6 6 12 12M6 18 18 6" />,
  };
  return (
    <svg
      width="20"
      height="20"
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.7"
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden="true"
      {...props}
    >
      {paths[name] || paths.overview}
    </svg>
  );
}

export function Notice({ children, kind = "info" }) {
  return children ? (
    <div
      className={`notice ${kind}`}
      role={kind === "error" ? "alert" : "status"}
    >
      {children}
    </div>
  ) : null;
}
export function Badge({ status }) {
  return (
    <span className={`badge ${status}`}>{statusLabels[status] || status}</span>
  );
}
export function Empty({ title, children }) {
  return (
    <div className="empty">
      <Icon name="overview" />
      <h3>{title}</h3>
      <p>{children}</p>
    </div>
  );
}
export function Modal({ title, children, onClose, busy = false }) {
  const dialog = useRef(null);
  useEffect(() => {
    const element = dialog.current;
    element.showModal();
    return () => element.close();
  }, []);
  return (
    <dialog
      ref={dialog}
      aria-labelledby="modal-title"
      onCancel={(event) => {
        event.preventDefault();
        if (!busy) onClose();
      }}
    >
      <div className="modal-header">
        <h2 id="modal-title">{title}</h2>
        <button
          className="icon-button"
          aria-label="Fermer"
          onClick={onClose}
          disabled={busy}
        >
          <Icon name="close" />
        </button>
      </div>
      {children}
    </dialog>
  );
}
export function Field({ label, hint, children, ...props }) {
  const id = useId();
  return (
    <div className="field" {...props}>
      <label htmlFor={id}>{label}</label>
      {cloneElement(children, {
        id,
        ...(hint ? { "aria-describedby": `${id}-hint` } : {}),
      })}
      {hint && <small id={`${id}-hint`}>{hint}</small>}
    </div>
  );
}
export function Search({ value, onChange, placeholder }) {
  return (
    <label className="search">
      <Icon name="search" />
      <input
        aria-label={placeholder}
        placeholder={placeholder}
        value={value}
        onChange={(e) => onChange(e.target.value)}
        type="search"
      />
    </label>
  );
}
export function ResourceNotice({ resource, label }) {
  return (
    <>
      <Notice kind="error">
        {resource.error &&
          `${label} : ${resource.error}${resource.data !== null ? " Les données affichées peuvent être anciennes." : ""}`}
      </Notice>
      {resource.loading && (
        <p className="loading" role="status">
          Chargement des {label.toLowerCase()}…
        </p>
      )}
    </>
  );
}
