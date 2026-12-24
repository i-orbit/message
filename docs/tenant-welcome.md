# Tenant welcome delivery

Deploy the shared framework first, then Message and IAM with their Liquibase migrations. Allow IAM to publish to `orbit.tenant.welcome` and Message to consume it as group `message-tenant-welcome`. Restrict access to this topic because it carries administrator contact details. If topic creation is disabled, provision the topic before enabling registration.

IAM queues the registration in its local transaction. Message creates one unread inbox item and pending email and SMS records. With no SMS sender registered, dispatch marks SMS as failed under the existing retry policy. The default Quartz job checks every two minutes. Configure Spring Mail with the production SMTP host, sender address and credentials. The example host in application.yml is a placeholder.
