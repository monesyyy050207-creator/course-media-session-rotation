public final class media_delivery_service {
    private final AuthPort auth;
    private final SessionLedger ledger;

    public media_delivery_service(AuthPort auth, SessionLedger ledger) {
        this.auth = auth;
        this.ledger = ledger;
    }

    public DeliveryReceipt deliver(MediaAsset asset, String currentRefreshToken) throws Exception {
        String next = auth.refresh(currentRefreshToken);
        ledger.rotate(currentRefreshToken, next);
        return new DeliveryReceipt(asset.courseId(), asset.assetId(), "delivered", next);
    }

    public void revoke(String sessionId) throws Exception {
        auth.revoke(sessionId);
        ledger.revoke(sessionId);
    }

    public interface AuthPort {
        String refresh(String token) throws Exception;
        void revoke(String sessionId) throws Exception;
    }

    public record MediaAsset(String courseId, String assetId, String processingState) {}
    public record DeliveryReceipt(String courseId, String assetId, String state, String replacementToken) {}

    public static final class SessionLedger {
        private String activeToken;
        private boolean revoked;
        public void rotate(String oldToken, String replacement) {
            if (activeToken != null && !activeToken.equals(oldToken)) throw new IllegalStateException("stale refresh token");
            activeToken = replacement;
            revoked = false;
        }
        public void revoke(String sessionId) { revoked = true; }
        public boolean accepts(String token) { return !revoked && token.equals(activeToken); }
    }

    public static void main(String[] args) throws Exception {
        String key = System.getenv("INFRAI_API_KEY");
        if (key == null || key.isBlank()) throw new IllegalStateException("INFRAI_API_KEY is required");
        String userId = System.getenv("INFRAI_USER_ID");
        if (userId == null || userId.isBlank()) throw new IllegalStateException("INFRAI_USER_ID is required (an existing user in your account)");
        infrai_auth_client client = new infrai_auth_client(key);
        String sessionEnvelope = client.createSession(userId);
        String sessionId = client.dataField(sessionEnvelope, "session_id");
        String refreshToken = client.dataField(sessionEnvelope, "refresh_token");
        AuthPort port = new AuthPort() {
            public String refresh(String token) throws Exception { return client.refreshSession(token); }
            public void revoke(String sessionId) throws Exception { client.revokeSession(sessionId); }
        };
        media_delivery_service service = new media_delivery_service(port, new SessionLedger());
        DeliveryReceipt receipt = service.deliver(new MediaAsset("course-java-101", "lesson-04.mp4", "processed"), refreshToken);
        service.revoke(sessionId);
        System.out.println(receipt);
    }
}
