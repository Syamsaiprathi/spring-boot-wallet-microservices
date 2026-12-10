import { useState } from 'react';
import { useAuth0 } from '@auth0/auth0-react';

export default function App() {
  const { isLoading, isAuthenticated, user, loginWithRedirect, logout, getAccessTokenSilently } = useAuth0();
  const [token, setToken] = useState<string>('');

  if (isLoading) return <p>Loading authentication...</p>;

  const handleGetToken = async () => {
  const accessToken = await getAccessTokenSilently();
  setToken(accessToken ?? '');
};

  return (
    <div style={{ padding: '2rem', fontFamily: 'sans-serif' }}>
      <h1>Digital Wallet</h1>
      {!isAuthenticated ? (
        <button onClick={() => loginWithRedirect()}>Log In with Auth0</button>
      ) : (
        <div>
          <p>Signed in as <strong>{user?.email}</strong></p>
          <p>Auth0 Subject (<code>sub</code>): <code>{user?.sub}</code></p>
          <button onClick={handleGetToken} style={{ marginRight: '1rem' }}>
            Fetch Access Token (JWT)
          </button>
          <button onClick={() => logout({ logoutParams: { returnTo: window.location.origin } })}>
            Log Out
          </button>
          {token && (
            <pre style={{ marginTop: '1rem', padding: '1rem', background: '#1e1e1e', color: '#0f0', overflowX: 'auto' }}>
              {token}
            </pre>
          )}
        </div>
      )}
    </div>
  );
}