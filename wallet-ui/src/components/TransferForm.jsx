import { useState } from "react";
import { submitTransfer } from "../api/walletApi";

export default function TransferForm({ wallets, getAccessTokenSilently, onTransferSuccess }) {
  const [fromUserId, setFromUserId] = useState(wallets[0]?.userId || "");
  const [toUserId, setToUserId] = useState(wallets[1]?.userId || "");
  const [amount, setAmount] = useState("");
  const [submitting, setSubmitting] = useState(false);
  const [status, setStatus] = useState(null);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setStatus(null);

    if (!fromUserId || !toUserId) {
      setStatus({ type: "error", message: "Select both source and destination wallets." });
      return;
    }
    if (fromUserId === toUserId) {
      setStatus({ type: "error", message: "Source and destination wallets must be different." });
      return;
    }
    if (Number(amount) <= 0) {
      setStatus({ type: "error", message: "Enter an amount greater than 0." });
      return;
    }

    try {
      setSubmitting(true);
      const token = await getAccessTokenSilently();
      const sourceWallet = wallets.find((w) => w.userId === fromUserId);

      await submitTransfer(token, {
        fromUserId,
        toUserId,
        amount,
        currency: sourceWallet?.currency || "USD",
      });

      setStatus({ type: "success", message: `Transferred $${Number(amount).toFixed(2)} successfully.` });
      setAmount("");
      onTransferSuccess();
    } catch (err) {
      setStatus({ type: "error", message: err.message });
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <section style={styles.container}>
      <h2 style={{ marginTop: 0 }}>Transfer Funds</h2>

      {status && (
        <div style={status.type === "success" ? styles.successBox : styles.errorBox}>
          {status.message}
        </div>
      )}

      <form onSubmit={handleSubmit} style={styles.form}>
        <label style={styles.label}>
          From Wallet
          <select
            value={fromUserId}
            onChange={(e) => setFromUserId(e.target.value)}
            style={styles.input}
          >
            <option value="">Select source wallet</option>
            {wallets.map((w) => (
              <option key={w.id} value={w.userId}>
                Wallet #{w.id} — ${Number(w.balance).toFixed(2)} {w.currency} ({w.userId.slice(0, 8)}...)
              </option>
            ))}
          </select>
        </label>

        <label style={styles.label}>
          To Wallet
          <select
            value={toUserId}
            onChange={(e) => setToUserId(e.target.value)}
            style={styles.input}
          >
            <option value="">Select destination wallet</option>
            {wallets.map((w) => (
              <option key={w.id} value={w.userId}>
                Wallet #{w.id} — ${Number(w.balance).toFixed(2)} {w.currency} ({w.userId.slice(0, 8)}...)
              </option>
            ))}
          </select>
        </label>

        <label style={styles.label}>
          Amount (USD)
          <input
            type="number"
            step="0.01"
            min="0.01"
            placeholder="25.00"
            value={amount}
            onChange={(e) => setAmount(e.target.value)}
            style={styles.input}
            required
          />
        </label>

        <button type="submit" disabled={submitting} style={styles.submitBtn}>
          {submitting ? "Processing Transfer..." : "Send Transfer"}
        </button>
      </form>
    </section>
  );
}

const styles = {
  container: {
    maxWidth: "520px",
    padding: "1.5rem",
    borderRadius: "12px",
    border: "1px solid #e2e8f0",
    background: "#ffffff",
    boxShadow: "0 1px 3px rgba(0,0,0,0.06)",
  },
  form: { display: "flex", flexDirection: "column", gap: "1rem" },
  label: { display: "flex", flexDirection: "column", gap: "0.35rem", fontSize: "0.9rem", fontWeight: 600 },
  input: {
    padding: "0.65rem 0.75rem",
    borderRadius: "8px",
    border: "1px solid #cbd5e1",
    fontSize: "0.95rem",
  },
  submitBtn: {
    marginTop: "0.5rem",
    padding: "0.75rem 1.25rem",
    borderRadius: "8px",
    border: "none",
    background: "#2563eb",
    color: "#ffffff",
    fontWeight: 600,
    fontSize: "0.95rem",
    cursor: "pointer",
  },
  successBox: {
    padding: "0.75rem 1rem",
    borderRadius: "8px",
    background: "#f0fdf4",
    color: "#166534",
    border: "1px solid #bbf7d0",
    marginBottom: "1rem",
  },
  errorBox: {
    padding: "0.75rem 1rem",
    borderRadius: "8px",
    background: "#fef2f2",
    color: "#b91c1c",
    border: "1px solid #fecaca",
    marginBottom: "1rem",
  },
};