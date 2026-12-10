export default function WalletDashboard({ wallets, loading, error, onRefresh }) {
  const totalBalance = wallets.reduce((sum, w) => sum + Number(w.balance || 0), 0);

  return (
    <section>
      <div style={styles.headerRow}>
        <div>
          <h2 style={{ margin: 0 }}>Wallet Dashboard</h2>
          <p style={styles.subtitle}>
            Total Balance: <strong>${totalBalance.toFixed(2)} USD</strong> across {wallets.length} wallets
          </p>
        </div>
        <button onClick={onRefresh} disabled={loading} style={styles.refreshBtn}>
          {loading ? "Refreshing..." : "Refresh Balances"}
        </button>
      </div>

      {error && <div style={styles.errorBox}>{error}</div>}

      {!loading && wallets.length === 0 && !error && (
        <p style={styles.subtitle}>No wallets found.</p>
      )}

      <div style={styles.grid}>
        {wallets.map((wallet) => (
          <div key={wallet.id} style={styles.card}>
            <div style={styles.cardTop}>
              <span style={styles.badge}>Wallet #{wallet.id}</span>
              <span style={styles.currency}>{wallet.currency}</span>
            </div>
            <div style={styles.balance}>${Number(wallet.balance).toFixed(2)}</div>
            <div style={styles.meta}>
              <div><strong>User ID:</strong> {wallet.userId}</div>
              <div>
                <strong>Updated:</strong>{" "}
                {wallet.updatedAt ? new Date(wallet.updatedAt).toLocaleString() : "—"}
              </div>
            </div>
          </div>
        ))}
      </div>
    </section>
  );
}

const styles = {
  headerRow: {
    display: "flex",
    justifyContent: "space-between",
    alignItems: "center",
    marginBottom: "1.25rem",
    gap: "1rem",
  },
  subtitle: { margin: "0.25rem 0 0", color: "#64748b", fontSize: "0.95rem" },
  refreshBtn: {
    padding: "0.55rem 1rem",
    color: "#0f172a",
    borderRadius: "8px",
    border: "1px solid #cbd5e1",
    background: "#fff",
    cursor: "pointer",
    fontWeight: 600,
  },
  errorBox: {
    padding: "0.75rem 1rem",
    borderRadius: "8px",
    background: "#fef2f2",
    color: "#b91c1c",
    border: "1px solid #fecaca",
    marginBottom: "1rem",
  },
  grid: {
    display: "grid",
    gridTemplateColumns: "repeat(auto-fill, minmax(260px, 1fr))",
    gap: "1rem",
  },
  card: {
    padding: "1.25rem",
    borderRadius: "12px",
    border: "1px solid #e2e8f0",
    background: "#ffffff",
    boxShadow: "0 1px 3px rgba(0,0,0,0.06)",
  },
  cardTop: { display: "flex", justifyContent: "space-between", marginBottom: "0.75rem" },
  badge: {
    fontSize: "0.8rem",
    fontWeight: 600,
    background: "#eff6ff",
    color: "#1d4ed8",
    padding: "0.2rem 0.55rem",
    borderRadius: "999px",
  },
  currency: { fontSize: "0.85rem", fontWeight: 700, color: "#475569" },
  balance: { fontSize: "1.75rem", fontWeight: 700, color: "#0f172a", marginBottom: "0.75rem" },
  meta: { fontSize: "0.78rem", color: "#64748b", lineHeight: 1.5, wordBreak: "break-all" },
};