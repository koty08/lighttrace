import { createFileRoute } from "@tanstack/react-router";
import { AuditRequest } from "../features/audit";

export const Route = createFileRoute("/")({
  component: AuditRequest,
});
