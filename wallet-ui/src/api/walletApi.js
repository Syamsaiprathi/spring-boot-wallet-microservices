const API_BASE_URL = import.meta.env.VITE_API_BASE_URL || "http://localhost:8085";

export async function fetchWallets(token) {
  const response = await fetch(`${API_BASE_URL}/api/v1/wallets`, {
    method: "GET",
    headers: {
      Authorization: `Bearer ${token}`,
      "Content-Type": "application/json",
    },
  });

  if (!response.ok) {
    throw new Error(`Failed to fetch wallets (${response.status})`);
  }
  return response.json();
}

export async function submitTransfer(token, { fromUserId, toUserId, amount, currency }) {
  const idempotencyKey = `ui-tx-${crypto.randomUUID()}`;

  const response = await fetch(`${API_BASE_URL}/api/v1/transactions/transfer`, {
    method: "POST",
    headers: {
      Authorization: `Bearer ${token}`,
      "Content-Type": "application/json",
      "Idempotency-Key": idempotencyKey,
    },
    body: JSON.stringify({
      sourceWalletId: fromUserId,
      destinationWalletId: toUserId,
      amount: Number(amount),
      currency: currency || "USD",
    }),
  });

  if (!response.ok) {
    const errorText = await response.text();
    throw new Error(errorText || `Transfer failed (${response.status})`);
  }
  return response.json();
}

export async function fetchTransactions(token) {
  const response = await fetch(`${API_BASE_URL}/api/v1/transactions`, {
    method: "GET",
    headers: {
      Authorization: `Bearer ${token}`,
      "Content-Type": "application/json",
    },
  });

  if (!response.ok) {
    throw new Error(`Failed to fetch transactions (${response.status})`);
  }
  return response.json();
}