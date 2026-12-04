public final class media_delivery_test {
    public static void main(String[] args) throws Exception {
        FakeAuth auth = new FakeAuth();
        media_delivery_service.SessionLedger ledger = new media_delivery_service.SessionLedger();
        ledger.rotate("old-refresh", "old-refresh");
        media_delivery_service service = new media_delivery_service(auth, ledger);

        media_delivery_service.DeliveryReceipt receipt = service.deliver(
                new media_delivery_service.MediaAsset("course-1", "lesson-1", "processed"), "old-refresh");

        if (!"new-refresh".equals(receipt.replacementToken()) || !ledger.accepts("new-refresh")) {
            throw new AssertionError("rotation must activate the replacement token");
        }
        boolean staleRejected = false;
        try { service.deliver(new media_delivery_service.MediaAsset("course-1", "lesson-2", "processed"), "old-refresh"); }
        catch (IllegalStateException expected) { staleRejected = true; }
        if (!staleRejected) throw new AssertionError("the consumed token must be rejected");
        System.out.println("media_delivery_test passed");
    }

    private static final class FakeAuth implements media_delivery_service.AuthPort {
        public String refresh(String token) { return "new-refresh"; }
        public void revoke(String sessionId) {}
    }
}
