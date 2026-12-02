import { AlertTriangle, CheckCircle2, Clock3 } from "lucide-react";

const COMPLETED_STATUSES = ["RESOLVED", "REJECTED", "CLOSED"];

function ComplaintSla({ complaint }) {
    if (!complaint?.targetResolutionAt || complaint.status === "REJECTED") {
        return null;
    }

    const completed = COMPLETED_STATUSES.includes(complaint.status);
    const overdue = Boolean(complaint.overdue) && !completed;
    const Icon = completed ? CheckCircle2 : overdue ? AlertTriangle : Clock3;

    return (
        <p className={`complaint-sla${overdue ? " is-overdue" : ""}`}>
            <Icon size={16} aria-hidden="true" />
            <span>
                <strong>
                    {completed ? "Resolution target" : overdue ? "Overdue since" : "Target resolution"}
                </strong>
                {" "}
                {new Date(complaint.targetResolutionAt).toLocaleString()}
                {completed ? " · Completed" : overdue ? " · Needs attention" : ""}
            </span>
        </p>
    );
}

export default ComplaintSla;
