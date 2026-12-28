# Tenant welcome delivery

See [message creation via Kafka](message-events.md) for deployment and topic migration. IAM supplies the TENANT_WELCOME delivery plan and uses the tenant ID as the stable welcome message ID.

IAM queues the registration in its local transaction. Message creates one unread inbox item and pending email and SMS records. With no SMS sender registered, dispatch marks SMS as failed under the existing retry policy. The default Quartz job checks every two minutes. Configure Spring Mail with the production SMTP host, sender address and credentials. The example host in application.yml is a placeholder.
