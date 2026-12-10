import { useEffect, useState, useCallback, useMemo } from "react";
import { fetchTransactions } from "../api/walletApi";

export default function TransactionHistory({ wallets = [], getAccessTokenSilently }) {
  const [transactions, setTransactions] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  const walletMap = useMemo(() => {
    const map = {};
    wallets.forEach((w) => {
      map[w.userId] = w.name || `Wallet #${w.id}`;
    });
    return map;
  }, [wallets]);

  const formatWallet = (uuid) => {
    const label = walletMap[uuid];
    return label ? `${label} (${uuid})` : uuid;
  };

  const loadHistory = useCallback(async () => {
    try {
      setLoading(true);
      setError(null);
      const token = await getAccessTokenSilently();
      const data = await fetchTransactions(token);
      setTransactions(data);
    } catch (err) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  }, [getAccessTokenSilently]);

  useEffect(() => {
    loadHistory();
  }, [loadHistory]);

  if (loading) return <p style={{ color: "#cbd5e1" }}>Loading transaction history...</p>;
  if (error) return <p style={{ color: "#f87171" }}>Error: {error}</p>;

  return (
    <div>
      <div style={styles.header}>
        <h2 style={{ margin: 0, color: "#fff" }}>Transaction History</h2>
        <button onClick={loadHistory} style={styles.refreshBtn}>
          Refresh
        </button>
      </div>

      {transactions.length === 0 ? (
        <p style={{ color: "#94a3b8" }}>No transactions found yet.</p>
      ) : (
        <div style={styles.list}>
          {transactions.map((tx) => (
            <div key={tx.id || tx.idempotencyKey} style={styles.card}>
              <div style={styles.topRow}>
                <span style={styles.amount}>
                  ${Number(tx.amount).toFixed(2)} {tx.currency || "USD"}
                </span>
                <span style={getStatusStyle(tx.status)}>{tx.status}</span>
              </div>

              <div style={styles.meta}>
                <div>
                  <strong>From:</strong> {formatWallet(tx.sourceWalletId)}
                </div>
                <div>
                  <strong>To:</strong> {formatWallet(tx.destinationWalletId)}
                </div>
                {tx.idempotencyKey && (
                  <div>
                    <strong>Key:</strong> {tx.idempotencyKey}
                  </div>
                )}
                {tx.createdAt && (
                  <div>
                    <strong>Date:</strong> {new Date(tx.createdAt).toLocaleString()}
                  </div>
                )}
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  );
}

function getStatusStyle(status) {
  const base = {
    padding: "0.2rem 0.6rem",
    borderRadius: "999px",
    fontSize: "0.75rem",
    fontWeight: 700,
  };
  if (status === "COMPLETED") return { ...base, background: "#dcfce7", color: "#166534" };
  if (status === "FAILED") return { ...base, background: "#fee2e2", color: "#991b1b" };
  return { ...base, background: "#fef9c3", color: "#854d0e" };
}

const styles = {
  header: {
    display: "flex",
    justifyContent: "space-between",
    alignItems: "center",
    marginBottom: "1rem",
  },
  refreshBtn: {
    padding: "0.45rem 0.9rem",
    borderRadius: "8px",
    border: "1px solid #cbd5e1",
    background: "#fff",
    color: "#0f172a",
    fontWeight: 600,
    cursor: "pointer",
  },
  list: { display: "grid", gap: "0.85rem" },
  card: {
    background: "#fff",
    color: "#0f172a",
    padding: "1rem 1.25rem",
    borderRadius: "12px",
    border: "1px solid #e2e8f0",
    textAlign: "left",
  },
  topRow: {
    display: "flex",
    justifyContent: "space-between",
    alignItems: "center",
    marginBottom: "0.6rem",
  },
  amount: { fontSize: "1.2rem", fontWeight: 700 },
  meta: { fontSize: "0.85rem", color: "#475569", display: "grid", gap: "0.2rem" },
};