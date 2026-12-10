import { useEffect, useState, useCallback } from "react";
import { useAuth0 } from "@auth0/auth0-react";
import { fetchWallets } from "./api/walletApi";
import WalletDashboard from "./components/WalletDashboard";
import TransferForm from "./components/TransferForm";
import TransactionHistory from "./components/TransactionHistory";

export default function App() {
  const { isLoading, isAuthenticated, user, loginWithRedirect, logout, getAccessTokenSilently } =
    useAuth0();

  const [activeTab, setActiveTab] = useState("dashboard");
  const [wallets, setWallets] = useState([]);
  const [loadingWallets, setLoadingWallets] = useState(false);
  const [error, setError] = useState(null);

  const loadWallets = useCallback(async () => {
    try {
      setLoadingWallets(true);
      setError(null);
      const token = await getAccessTokenSilently();
      const data = await fetchWallets(token);
      setWallets(data);
    } catch (err) {
      setError(err.message);
    } finally {
      setLoadingWallets(false);
    }
  }, [getAccessTokenSilently]);

  useEffect(() => {
    if (isAuthenticated) {
      loadWallets();
    }
  }, [isAuthenticated, loadWallets]);

  if (isLoading) return <div style={styles.page}>Loading authentication...</div>;

  return (
    <div style={styles.page}>
      <header style={styles.navbar}>
        <h1 style={{ margin: 0, fontSize: "1.35rem" }}>Digital Wallet</h1>
        {isAuthenticated ? (
          <div style={styles.navRight}>
            <span style={{ fontSize: "0.9rem", color: "#475569" }}>{user?.email}</span>
            <button
              onClick={() => logout({ logoutParams: { returnTo: window.location.origin } })}
              style={styles.logoutBtn}
            >
              Log Out
            </button>
          </div>
        ) : (
          <button onClick={() => loginWithRedirect()} style={styles.loginBtn}>
            Log In with Auth0
          </button>
        )}
      </header>

      {isAuthenticated ? (
        <main>
          <div style={styles.tabs}>
            <button
              onClick={() => setActiveTab("dashboard")}
              style={activeTab === "dashboard" ? styles.activeTab : styles.tab}
            >
              Dashboard
            </button>
            <button
              onClick={() => setActiveTab("history")}
              style={activeTab === "history" ? styles.activeTab : styles.tab}
            >
            History
          </button>
            <button
              onClick={() => setActiveTab("transfer")}
              style={activeTab === "transfer" ? styles.activeTab : styles.tab}
            >
              Transfer
            </button>
          </div>

          {activeTab === "dashboard" && (
            <WalletDashboard
              wallets={wallets}
              loading={loadingWallets}
              error={error}
              onRefresh={loadWallets}
            />
          )}
          {activeTab === "transfer" && (
            <TransferForm
              wallets={wallets}
              getAccessTokenSilently={getAccessTokenSilently}
              onTransferSuccess={loadWallets}
            />
          )}
          {activeTab === "history" && (
            <TransactionHistory
              wallets={wallets}
              getAccessTokenSilently={getAccessTokenSilently}
            />
          )}
        </main>
      ) : (
        <p style={{ color: "#64748b" }}>Sign in with Auth0 to view your wallets and send transfers.</p>
      )}
    </div>
  );
}

const styles = {
  page: {
    maxWidth: "960px",
    margin: "0 auto",
    padding: "2rem 1.25rem",
    fontFamily: "system-ui, -apple-system, sans-serif",
    color: "#0f172a",
  },
  navbar: {
    display: "flex",
    justifyContent: "space-between",
    alignItems: "center",
    paddingBottom: "1rem",
    marginBottom: "1.5rem",
    borderBottom: "1px solid #e2e8f0",
  },
  navRight: { display: "flex", alignItems: "center", gap: "1rem" },
  loginBtn: {
    padding: "0.55rem 1.1rem",
    borderRadius: "8px",
    border: "none",
    background: "#2563eb",
    color: "#fff",
    fontWeight: 600,
    cursor: "pointer",
  },
  logoutBtn: {
    padding: "0.45rem 0.9rem",
    borderRadius: "8px",
    border: "1px solid #cbd5e1",
    background: "#0f172a",
    cursor: "pointer",
  },
  tabs: { display: "flex", gap: "0.5rem", marginBottom: "1.5rem" },
  tab: {
    padding: "0.55rem 1.1rem",
    borderRadius: "8px",
    border: "1px solid #e2e8f0",
    background: "#0f172a",
    cursor: "pointer",
    fontWeight: 600,
  },
  activeTab: {
    padding: "0.55rem 1.1rem",
    borderRadius: "8px",
    border: "1px solid #2563eb",
    background: "#2563eb",
    color: "#fff",
    cursor: "pointer",
    fontWeight: 600,
  },
};