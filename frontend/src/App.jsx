import { useEffect, useState } from "react";
import Beneficiaries from "./Beneficiaries.jsx";
import Transfers from "./Transfers.jsx";
import Chat from "./Chat.jsx";
import { useResource } from "./useResource.js";
import {
  Badge,
  Empty,
  Icon,
  ResourceNotice,
  date,
  fullName,
  money,
} from "./ui.jsx";

const pages = [
  ["overview", "Vue d’ensemble", "overview"],
  ["beneficiaries", "Bénéficiaires", "beneficiaries"],
  ["transfers", "Virements", "transfers"],
  ["chat", "Assistant bancaire", "chat"],
];
const currentPage = () =>
  pages.some(([key]) => key === window.location.hash.slice(1))
    ? window.location.hash.slice(1)
    : "overview";

function Overview({ beneficiaries, transfers, navigate }) {
  const rows = [...(transfers.data || [])].sort(
    (a, b) => new Date(b.date) - new Date(a.date),
  );
  const pending = transfers.data?.filter(
    (item) => item.status === "PENDING",
  ).length;
  const executed = transfers.data?.filter(
    (item) => item.status === "EXECUTED",
  ).length;
  return (
    <>
      <div className="page-title">
        <div>
          <span className="eyebrow">VOTRE ESPACE BANCAIRE</span>
          <h1>Vue d’ensemble</h1>
          <p>Vos bénéficiaires et vos opérations, au même endroit.</p>
        </div>
        <button
          className="secondary"
          disabled={beneficiaries.loading || transfers.loading}
          onClick={() => {
            beneficiaries.refresh();
            transfers.refresh();
          }}
        >
          <Icon name="refresh" />
          Actualiser
        </button>
      </div>
      <section className="hero">
        <div>
          <span className="hero-label">UNE BANQUE PLUS SIMPLE</span>
          <h2>
            Vos opérations,
            <br />
            en toute clarté.
          </h2>
          <p>
            Préparez un virement, suivez son état
            <br className="desktop-break" /> et gardez une vue sur l’essentiel.
          </p>
          <button
            className="light-button"
            onClick={() => navigate("transfers")}
          >
            Voir mes virements <Icon name="arrow" />
          </button>
        </div>
        <div className="hero-art" aria-hidden="true">
          <div className="orbit one" />
          <div className="orbit two" />
          <div className="art-tile">
            <Icon name="transfers" width="52" height="52" />
          </div>
          <span className="art-dot" />
        </div>
      </section>
      <div className="stats">
        {[
          [
            "Bénéficiaires",
            beneficiaries.data?.length,
            "Votre répertoire",
            "beneficiaries",
          ],
          ["Virements en attente", pending, "À traiter", "transfers"],
          ["Virements exécutés", executed, "Opérations terminées", "overview"],
        ].map(([label, value, detail, icon]) => (
          <section className="stat" key={label}>
            <div>
              <span>{label}</span>
              <strong>{value ?? "—"}</strong>
              <small>{detail}</small>
            </div>
            <span className="stat-icon">
              <Icon name={icon} />
            </span>
          </section>
        ))}
      </div>
      <ResourceNotice resource={beneficiaries} label="Bénéficiaires" />
      <ResourceNotice resource={transfers} label="Virements" />
      <div className="overview-grid">
        <section className="panel">
          <div className="section-heading">
            <div>
              <span className="eyebrow">ACTIVITÉ</span>
              <h2>Derniers virements</h2>
            </div>
            <button
              className="text-button"
              onClick={() => navigate("transfers")}
            >
              Tout voir <Icon name="arrow" />
            </button>
          </div>
          {rows.length ? (
            <div className="activity">
              {rows.slice(0, 4).map((item) => (
                <div className="activity-row" key={item.id}>
                  <span className="activity-icon">
                    <Icon name="transfers" />
                  </span>
                  <div className="activity-person">
                    <strong>
                      {fullName(
                        beneficiaries.data?.find(
                          (b) => b.id === item.beneficiaryId,
                        ),
                      )}
                    </strong>
                    <small>{date(item.date)}</small>
                  </div>
                  <div className="activity-amount">
                    <strong>{money(item.amount)}</strong>
                    <Badge status={item.status} />
                  </div>
                </div>
              ))}
            </div>
          ) : (
            !transfers.loading &&
            !transfers.error && (
              <Empty title="Votre activité commence ici">
                Créez un bénéficiaire puis votre premier virement.
              </Empty>
            )
          )}
        </section>
        <section className="assistant-card">
          <span className="assistant-icon">
            <Icon name="chat" />
          </span>
          <span className="eyebrow">À VOTRE ÉCOUTE</span>
          <h2>
            Une question ?<br />
            Demandez à l’assistant.
          </h2>
          <p>
            Retrouvez vos bénéficiaires et le statut de vos virements avec une
            simple question.
          </p>
          <button className="text-button" onClick={() => navigate("chat")}>
            Ouvrir l’assistant <Icon name="arrow" />
          </button>
        </section>
      </div>
    </>
  );
}

export default function App() {
  const [page, setPage] = useState(currentPage);
  const [initialBeneficiary, setInitialBeneficiary] = useState("");
  const beneficiaries = useResource("/beneficiaries");
  const transfers = useResource("/transfers");
  const chatStatus = useResource("/chat/status");
  useEffect(() => {
    const update = () => setPage(currentPage());
    window.addEventListener("hashchange", update);
    return () => window.removeEventListener("hashchange", update);
  }, []);
  useEffect(() => {
    document.title = `${pages.find(([key]) => key === page)[1]} — Atlas`;
  }, [page]);
  function navigate(key) {
    window.location.hash = key;
  }
  return (
    <div className="app-shell">
      <a
        className="skip-link"
        href="#main-content"
        onClick={(event) => {
          event.preventDefault();
          document.getElementById("main-content").focus();
        }}
      >
        Aller au contenu
      </a>
      <aside className="sidebar">
        <a className="brand" href="#overview" aria-label="Atlas, accueil">
          <span className="brand-symbol">
            a<span>.</span>
          </span>
          <div>
            atlas<small>ESPACE BANCAIRE</small>
          </div>
        </a>
        <div className="nav-label">VOTRE ESPACE</div>
        <nav aria-label="Navigation principale">
          {pages.map(([key, label, icon]) => (
            <a
              key={key}
              href={`#${key}`}
              aria-current={page === key ? "page" : undefined}
            >
              <Icon name={icon} />
              <span>{label}</span>
              {page === key && <span className="nav-dot" />}
            </a>
          ))}
        </nav>
        <div className="sidebar-bottom">
          <span className="demo-icon">E</span>
          <div>
            <strong>Projet ENSET</strong>
            <small>Démonstration bancaire</small>
          </div>
        </div>
      </aside>
      <div className="workspace">
        <header className="topbar">
          <span>
            Espace personnel{" "}
            <span className="breadcrumb">
              / {pages.find(([key]) => key === page)[1]}
            </span>
          </span>
          <span className="demo-badge">
            <span />
            Mode démonstration
          </span>
        </header>
        <main id="main-content" tabIndex="-1">
          {page === "overview" && (
            <Overview
              beneficiaries={beneficiaries}
              transfers={transfers}
              navigate={navigate}
            />
          )}
          {page === "beneficiaries" && (
            <Beneficiaries
              resource={beneficiaries}
              onTransfer={(id) => {
                setInitialBeneficiary(id);
                navigate("transfers");
              }}
            />
          )}
          {page === "transfers" && (
            <Transfers
              resource={transfers}
              beneficiaries={beneficiaries}
              initialBeneficiary={initialBeneficiary}
              clearInitial={() => setInitialBeneficiary("")}
            />
          )}
          <div hidden={page !== "chat"}>
            <Chat status={chatStatus} active={page === "chat"} />
          </div>
          <footer className="page-footer">
            <span>ATLAS · ENSET MOHAMMEDIA</span>
            <span>POC bancaire · Soldes simulés · Aucun débit réel</span>
          </footer>
        </main>
      </div>
    </div>
  );
}
