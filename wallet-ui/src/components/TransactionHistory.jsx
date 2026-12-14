import { useEffect, useState, useCallback, useMemo } from "react";
import { fetchTransactions, reverseTransaction } from "../api/walletApi";

const PAGE_SIZE = 10;

const truncateId = (value, startLen = 8, endLen = 4) => {
  if (!value) return "N/A";
  if (value.length <= startLen + endLen + 1) return value;
  return `${value.slice(0, startLen)}…${value.slice(-endLen)}`;
};

const formatRelativeTime = (isoString) => {
  if (!isoString) return "Unknown date";
  const date = new Date(isoString);
  const diffSec = Math.floor((Date.now() - date.getTime()) / 1000);

  if (diffSec < 60) return "Just now";
  const diffMin = Math.floor(diffSec / 60);
  if (diffMin < 60) return `${diffMin} min${diffMin === 1 ? "" : "s"} ago`;
  const diffHr = Math.floor(diffMin / 60);
  if (diffHr < 24) return `${diffHr} hour${diffHr === 1 ? "" : "s"} ago`;
  const diffDays = Math.floor(diffHr / 24);
  if (diffDays < 7) return `${diffDays} day${diffDays === 1 ? "" : "s"} ago`;

  return date.toLocaleDateString();
};

function CopyableId({ value, startLen = 8, endLen = 4 }) {
  const [copied, setCopied] = useState(false);

  if (!value) return <span style={styles.mono}>N/A</span>;

  const handleCopy = async () => {
    try {
      await navigator.clipboard.writeText(value);
      setCopied(true);
      setTimeout(() => setCopied(false), 1500);
    } catch (err) {
      console.error("Failed to copy:", err);
    }
  };

  return (
    <span style={styles.copyableWrap} title={value}>
      <code style={styles.mono}>{truncateId(value, startLen, endLen)}</code>
      <button
        type="button"
        onClick={handleCopy}
        aria-label={`Copy ${value}`}
        title={copied ? "Copied!" : "Copy full ID"}
        style={{
          ...styles.copyBtn,
          color: copied ? "#34d399" : "#94a3b8",
        }}
      >
        {copied ? (
          <svg viewBox="0 0 20 20" fill="currentColor" style={styles.iconXs}>
            <path
              fillRule="evenodd"
              d="M16.704 5.29a1 1 0 010 1.42l-7.5 7.5a1 1 0 01-1.414 0l-3.5-3.5a1 1 0 111.414-1.42l2.793 2.794 6.793-6.794a1 1 0 011.414 0z"
              clipRule="evenodd"
            />
          </svg>
        ) : (
          <svg viewBox="0 0 20 20" fill="currentColor" style={styles.iconXs}>
            <path d="M8 2a2 2 0 00-2 2v1H5a2 2 0 00-2 2v9a2 2 0 002 2h7a2 2 0 002-2v-1h1a2 2 0 002-2V4a2 2 0 00-2-2H8zm0 2h7v9h-1V7a2 2 0 00-2-2H8V4zM5 7h7v9H5V7z" />
          </svg>
        )}
      </button>
    </span>
  );
}

export default function TransactionHistory({ wallets = [], getAccessTokenSilently }) {
  const [transactions, setTransactions] = useState([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);

  const [filters, setFilters] = useState({
    walletId: "",
    status: "",
    fromDate: "",
    toDate: "",
    search: "",
  });

  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [error, setError] = useState(null);
  const [reversingId, setReversingId] = useState(null);
  const [actionError, setActionError] = useState(null);

  const walletMap = useMemo(() => {
    const map = {};
    wallets.forEach((w) => {
      map[w.userId] = w.name || `Wallet #${w.id}`;
    });
    return map;
  }, [wallets]);

  const reversedIds = useMemo(() => {
    const set = new Set();
    transactions.forEach((tx) => {
      if (tx.idempotencyKey?.startsWith("rev-")) {
        set.add(tx.idempotencyKey.replace("rev-", ""));
      }
    });
    return set;
  }, [transactions]);

  const loadHistory = useCallback(
    async (isManualRefresh = false) => {
      try {
        if (isManualRefresh) {
          setRefreshing(true);
        } else {
          setLoading(true);
        }
        setError(null);
        const token = await getAccessTokenSilently();
        const data = await fetchTransactions(token, {
          ...filters,
          page,
          size: PAGE_SIZE,
        });

        if (Array.isArray(data)) {
          setTransactions(data);
          setTotalElements(data.length);
          setTotalPages(1);
        } else {
          setTransactions(data.content || []);
          setTotalElements(data.totalElements ?? 0);
          setTotalPages(data.totalPages ?? 0);
        }
      } catch (err) {
        setError(err.message);
      } finally {
        setLoading(false);
        setRefreshing(false);
      }
    },
    [getAccessTokenSilently, filters, page]
  );

  useEffect(() => {
    loadHistory(false);
  }, [loadHistory]);

  const handleReverse = async (tx) => {
    const confirmed = window.confirm(
      `Reverse $${Number(tx.amount).toFixed(2)} ${tx.currency || "USD"}? ` +
        `This will create a new reversing ledger entry and return funds to the source wallet.`
    );
    if (!confirmed) return;

    try {
      setReversingId(tx.id);
      setActionError(null);
      const token = await getAccessTokenSilently();
      await reverseTransaction(token, tx.id);
      await loadHistory(true);
    } catch (err) {
      setActionError(err.message);
    } finally {
      setReversingId(null);
    }
  };

  const updateFilter = (key, value) => {
    setPage(0);
    setFilters((prev) => ({ ...prev, [key]: value }));
  };

  const clearFilters = () => {
    setPage(0);
    setFilters({
      walletId: "",
      status: "",
      fromDate: "",
      toDate: "",
      search: "",
    });
  };

  const hasActiveFilters = Object.values(filters).some(Boolean);

  const pageVolume = useMemo(
    () => transactions.reduce((sum, tx) => sum + Number(tx.amount || 0), 0),
    [transactions]
  );

  const exportToCsv = () => {
    if (transactions.length === 0) return;

    const headers = [
      "Date",
      "Status",
      "Amount",
      "Currency",
      "From Wallet",
      "From ID",
      "To Wallet",
      "To ID",
      "Idempotency Key",
    ];

    const escapeCsv = (val) => `"${String(val ?? "").replace(/"/g, '""')}"`;

    const rows = transactions.map((tx) => [
      tx.createdAt ? new Date(tx.createdAt).toISOString() : "",
      tx.status || "",
      Number(tx.amount || 0).toFixed(2),
      tx.currency || "USD",
      walletMap[tx.sourceWalletId] || "Unknown",
      tx.sourceWalletId || "",
      walletMap[tx.destinationWalletId] || "Unknown",
      tx.destinationWalletId || "",
      tx.idempotencyKey || "",
    ]);

    const csvContent = [headers, ...rows]
      .map((row) => row.map(escapeCsv).join(","))
      .join("\n");

    const blob = new Blob([csvContent], { type: "text/csv;charset=utf-8;" });
    const url = URL.createObjectURL(blob);
    const link = document.createElement("a");
    link.href = url;
    link.download = `wallet-transactions-${new Date().toISOString().slice(0, 10)}.csv`;
    link.click();
    URL.revokeObjectURL(url);
  };

  return (
    <div>
      <style>{`
        @keyframes txSpin {
          from { transform: rotate(0deg); }
          to { transform: rotate(360deg); }
        }
      `}</style>

      {/* Header + Action Buttons */}
      <div style={styles.header}>
        <h2 style={{ margin: 0, color: "#f8fafc" }}>Transaction History</h2>
        <div style={styles.headerActions}>
          <button
            type="button"
            onClick={exportToCsv}
            disabled={transactions.length === 0}
            style={{
              ...styles.actionBtn,
              opacity: transactions.length === 0 ? 0.5 : 1,
              cursor: transactions.length === 0 ? "not-allowed" : "pointer",
            }}
          >
            Export CSV
          </button>

          <button
            type="button"
            onClick={() => loadHistory(true)}
            disabled={refreshing}
            style={{
              ...styles.actionBtn,
              opacity: refreshing ? 0.65 : 1,
              cursor: refreshing ? "not-allowed" : "pointer",
            }}
          >
            <svg
              viewBox="0 0 24 24"
              fill="none"
              stroke="currentColor"
              strokeWidth="2"
              style={{
                ...styles.iconSm,
                animation: refreshing ? "txSpin 0.8s linear infinite" : "none",
              }}
            >
              <path
                strokeLinecap="round"
                strokeLinejoin="round"
                d="M4 4v5h.582m15.356 2A8.001 8.001 0 004.582 9m0 0H9m11 11v-5h-.581m0 0a8.003 8.003 0 01-15.357-2m15.357 2H15"
              />
            </svg>
            <span>{refreshing ? "Refreshing..." : "Refresh"}</span>
          </button>
        </div>
      </div>

      {/* Filter & Search Bar */}
      <div style={styles.filterBar}>
        <input
          type="text"
          placeholder="Search idempotency key..."
          value={filters.search}
          onChange={(e) => updateFilter("search", e.target.value)}
          style={styles.input}
        />

        <select
          value={filters.walletId}
          onChange={(e) => updateFilter("walletId", e.target.value)}
          style={styles.select}
        >
          <option value="">All Wallets</option>
          {wallets.map((w) => (
            <option key={w.userId} value={w.userId}>
              {w.name || `Wallet #${w.id}`}
            </option>
          ))}
        </select>

        <select
          value={filters.status}
          onChange={(e) => updateFilter("status", e.target.value)}
          style={styles.select}
        >
          <option value="">All Statuses</option>
          <option value="COMPLETED">COMPLETED</option>
          <option value="PENDING">PENDING</option>
          <option value="FAILED">FAILED</option>
          <option value="REVERSED">REVERSED</option>
        </select>

        <input
          type="date"
          aria-label="From date"
          value={filters.fromDate}
          onChange={(e) => updateFilter("fromDate", e.target.value)}
          style={styles.dateInput}
        />

        <input
          type="date"
          aria-label="To date"
          value={filters.toDate}
          onChange={(e) => updateFilter("toDate", e.target.value)}
          style={styles.dateInput}
        />

        {hasActiveFilters && (
          <button type="button" onClick={clearFilters} style={styles.clearBtn}>
            Clear
          </button>
        )}
      </div>

      {/* Summary Strip */}
      {!loading && !error && (
        <div style={styles.summaryStrip}>
          <span>
            <strong>{totalElements}</strong>{" "}
            {totalElements === 1 ? "transaction" : "transactions"} matched
          </span>
          <span style={styles.summaryDivider}>·</span>
          <span>
            Page volume: <strong>${pageVolume.toFixed(2)} USD</strong>
          </span>
        </div>
      )}

      {/* Reversal Error Banner */}
      {actionError && (
        <div style={{ ...styles.alertBox, ...styles.alertFailed, marginBottom: "0.9rem" }}>
          <strong>Reversal error:</strong> {actionError}
        </div>
      )}

      {loading ? (
        <p style={{ color: "#cbd5e1" }}>Loading transaction history...</p>
      ) : error ? (
        <p style={{ color: "#f87171" }}>Error: {error}</p>
      ) : transactions.length === 0 ? (
        <div style={styles.emptyState}>
          {hasActiveFilters
            ? "No transactions match your current filters."
            : "No transactions found yet."}
        </div>
      ) : (
        <>
          <div style={styles.list}>
            {transactions.map((tx) => {
              const status = (tx.status || "PENDING").toUpperCase();
              const fromLabel = walletMap[tx.sourceWalletId];
              const toLabel = walletMap[tx.destinationWalletId];
              const failureReason = tx.failureReason || tx.errorMessage || tx.reason;

              return (
                <div key={tx.id || tx.idempotencyKey} style={styles.card}>
                  <div style={styles.topRow}>
                    <span style={styles.amount}>
                      ${Number(tx.amount).toFixed(2)} {tx.currency || "USD"}
                    </span>
                    <div style={{ display: "flex", alignItems: "center", gap: "0.5rem" }}>
                      {status === "COMPLETED" && tx.id && !reversedIds.has(String(tx.id)) && (
                        <button
                          type="button"
                          onClick={() => handleReverse(tx)}
                          disabled={reversingId === tx.id}
                          style={{
                            ...styles.reverseBtn,
                            opacity: reversingId === tx.id ? 0.6 : 1,
                            cursor: reversingId === tx.id ? "not-allowed" : "pointer",
                          }}
                        >
                          {reversingId === tx.id ? "Reversing..." : "Reverse"}
                        </button>
                      )}
                      <span style={getStatusStyle(status)}>{status}</span>
                    </div>
                  </div>

                  <div style={styles.meta}>
                    <div style={styles.row}>
                      <strong style={styles.label}>From:</strong>
                      {fromLabel && <span style={styles.walletName}>{fromLabel}</span>}
                      <CopyableId value={tx.sourceWalletId} />
                    </div>

                    <div style={styles.row}>
                      <strong style={styles.label}>To:</strong>
                      {toLabel && <span style={styles.walletName}>{toLabel}</span>}
                      <CopyableId value={tx.destinationWalletId} />
                    </div>

                    {tx.idempotencyKey && (
                      <div style={styles.row}>
                        <strong style={styles.label}>Key:</strong>
                        <CopyableId value={tx.idempotencyKey} startLen={12} endLen={5} />
                      </div>
                    )}

                    {tx.createdAt && (
                      <div style={styles.row}>
                        <strong style={styles.label}>Date:</strong>
                        <span
                          style={styles.time}
                          title={new Date(tx.createdAt).toLocaleString()}
                        >
                          {formatRelativeTime(tx.createdAt)}
                        </span>
                      </div>
                    )}
                  </div>

                  {(status === "FAILED" || status === "REVERSED") && (
                    <div
                      style={{
                        ...styles.alertBox,
                        ...(status === "FAILED" ? styles.alertFailed : styles.alertReversed),
                      }}
                    >
                      <strong>
                        {status === "FAILED" ? "Transfer failed:" : "Saga rollback:"}
                      </strong>{" "}
                      {failureReason ||
                        (status === "REVERSED"
                          ? "Funds were automatically credited back to the source wallet."
                          : "Unable to complete transfer.")}
                    </div>
                  )}
                </div>
              );
            })}
          </div>

          {/* Pagination Controls */}
          {totalPages > 1 && (
            <div style={styles.pagination}>
              <button
                type="button"
                onClick={() => setPage((p) => Math.max(0, p - 1))}
                disabled={page === 0}
                style={{
                  ...styles.pageBtn,
                  opacity: page === 0 ? 0.45 : 1,
                  cursor: page === 0 ? "not-allowed" : "pointer",
                }}
              >
                ← Previous
              </button>

              <span style={styles.pageInfo}>
                Page {page + 1} of {totalPages}
              </span>

              <button
                type="button"
                onClick={() => setPage((p) => Math.min(totalPages - 1, p + 1))}
                disabled={page + 1 >= totalPages}
                style={{
                  ...styles.pageBtn,
                  opacity: page + 1 >= totalPages ? 0.45 : 1,
                  cursor: page + 1 >= totalPages ? "not-allowed" : "pointer",
                }}
              >
                Next →
              </button>
            </div>
          )}
        </>
      )}
    </div>
  );
}

function getStatusStyle(status) {
  const base = {
    padding: "0.22rem 0.65rem",
    borderRadius: "999px",
    fontSize: "0.72rem",
    fontWeight: 700,
    letterSpacing: "0.04em",
    border: "1px solid transparent",
  };
  if (status === "COMPLETED") {
    return {
      ...base,
      background: "rgba(16, 185, 129, 0.14)",
      color: "#34d399",
      borderColor: "rgba(16, 185, 129, 0.3)",
    };
  }
  if (status === "FAILED") {
    return {
      ...base,
      background: "rgba(239, 68, 68, 0.14)",
      color: "#f87171",
      borderColor: "rgba(239, 68, 68, 0.3)",
    };
  }
  if (status === "REVERSED") {
    return {
      ...base,
      background: "rgba(168, 85, 247, 0.14)",
      color: "#c084fc",
      borderColor: "rgba(168, 85, 247, 0.3)",
    };
  }
  return {
    ...base,
    background: "rgba(245, 158, 11, 0.14)",
    color: "#fbbf24",
    borderColor: "rgba(245, 158, 11, 0.3)",
  };
}

const styles = {
  header: {
    display: "flex",
    justifyContent: "space-between",
    alignItems: "center",
    marginBottom: "1rem",
    gap: "0.75rem",
    flexWrap: "wrap",
  },
  headerActions: {
    display: "flex",
    alignItems: "center",
    gap: "0.5rem",
  },
  actionBtn: {
    display: "inline-flex",
    alignItems: "center",
    gap: "0.45rem",
    padding: "0.45rem 0.9rem",
    borderRadius: "8px",
    border: "1px solid #334155",
    background: "#1e293b",
    color: "#e2e8f0",
    fontWeight: 600,
    fontSize: "0.85rem",
  },
  reverseBtn: {
    padding: "0.22rem 0.65rem",
    borderRadius: "6px",
    border: "1px solid rgba(168, 85, 247, 0.4)",
    background: "rgba(168, 85, 247, 0.12)",
    color: "#d8b4fe",
    fontSize: "0.75rem",
    fontWeight: 600,
  },
  filterBar: {
    display: "flex",
    flexWrap: "wrap",
    gap: "0.55rem",
    marginBottom: "0.85rem",
    padding: "0.75rem",
    background: "#111827",
    border: "1px solid #26334a",
    borderRadius: "10px",
  },
  input: {
    flex: "1 1 180px",
    padding: "0.45rem 0.7rem",
    borderRadius: "6px",
    border: "1px solid #334155",
    background: "#1e293b",
    color: "#f1f5f9",
    fontSize: "0.85rem",
  },
  select: {
    padding: "0.45rem 0.65rem",
    borderRadius: "6px",
    border: "1px solid #334155",
    background: "#1e293b",
    color: "#f1f5f9",
    fontSize: "0.85rem",
  },
  dateInput: {
    padding: "0.42rem 0.6rem",
    borderRadius: "6px",
    border: "1px solid #334155",
    background: "#1e293b",
    color: "#f1f5f9",
    fontSize: "0.83rem",
    colorScheme: "dark",
  },
  clearBtn: {
    padding: "0.45rem 0.75rem",
    borderRadius: "6px",
    border: "1px solid #475569",
    background: "transparent",
    color: "#cbd5e1",
    fontSize: "0.82rem",
    fontWeight: 600,
    cursor: "pointer",
  },
  summaryStrip: {
    display: "flex",
    alignItems: "center",
    gap: "0.6rem",
    marginBottom: "0.9rem",
    padding: "0.55rem 0.85rem",
    borderRadius: "8px",
    background: "rgba(30, 41, 59, 0.65)",
    border: "1px solid #26334a",
    color: "#cbd5e1",
    fontSize: "0.85rem",
  },
  summaryDivider: {
    color: "#475569",
  },
  list: {
    display: "grid",
    gap: "0.85rem",
  },
  card: {
    background: "#161f30",
    color: "#f1f5f9",
    padding: "1.1rem 1.3rem",
    borderRadius: "12px",
    border: "1px solid #26334a",
    boxShadow: "0 4px 12px rgba(0, 0, 0, 0.25)",
    textAlign: "left",
  },
  topRow: {
    display: "flex",
    justifyContent: "space-between",
    alignItems: "center",
    marginBottom: "0.7rem",
  },
  amount: {
    fontSize: "1.25rem",
    fontWeight: 700,
    color: "#f8fafc",
  },
  meta: {
    fontSize: "0.86rem",
    color: "#cbd5e1",
    display: "grid",
    gap: "0.38rem",
  },
  row: {
    display: "flex",
    alignItems: "center",
    flexWrap: "wrap",
    gap: "0.35rem",
  },
  label: {
    color: "#94a3b8",
    minWidth: "2.9rem",
  },
  walletName: {
    color: "#e2e8f0",
    fontWeight: 500,
  },
  copyableWrap: {
    display: "inline-flex",
    alignItems: "center",
    gap: "0.25rem",
  },
  mono: {
    fontFamily: "ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace",
    fontSize: "0.8rem",
    color: "#94a3b8",
    background: "rgba(15, 23, 42, 0.7)",
    padding: "0.1rem 0.38rem",
    borderRadius: "5px",
    border: "1px solid #1e293b",
  },
  copyBtn: {
    display: "inline-flex",
    alignItems: "center",
    justifyContent: "center",
    padding: "0.2rem",
    border: "none",
    background: "transparent",
    cursor: "pointer",
  },
  time: {
    color: "#cbd5e1",
    borderBottom: "1px dotted #475569",
    cursor: "help",
  },
  alertBox: {
    marginTop: "0.8rem",
    padding: "0.6rem 0.8rem",
    borderRadius: "8px",
    fontSize: "0.82rem",
    lineHeight: 1.4,
  },
  alertFailed: {
    background: "rgba(239, 68, 68, 0.1)",
    border: "1px solid rgba(239, 68, 68, 0.28)",
    color: "#fca5a5",
  },
  alertReversed: {
    background: "rgba(168, 85, 247, 0.1)",
    border: "1px solid rgba(168, 85, 247, 0.28)",
    color: "#d8b4fe",
  },
  emptyState: {
    textAlign: "center",
    padding: "2rem 1rem",
    color: "#94a3b8",
    background: "#161f30",
    border: "1px dashed #334155",
    borderRadius: "12px",
  },
  pagination: {
    display: "flex",
    justifyContent: "space-between",
    alignItems: "center",
    marginTop: "1rem",
    paddingTop: "0.75rem",
    borderTop: "1px solid #26334a",
  },
  pageBtn: {
    padding: "0.45rem 0.85rem",
    borderRadius: "8px",
    border: "1px solid #334155",
    background: "#1e293b",
    color: "#e2e8f0",
    fontSize: "0.84rem",
    fontWeight: 600,
  },
  pageInfo: {
    color: "#94a3b8",
    fontSize: "0.85rem",
  },
  iconXs: {
    width: "0.9rem",
    height: "0.9rem",
  },
  iconSm: {
    width: "0.95rem",
    height: "0.95rem",
  },
};