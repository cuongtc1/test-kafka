import type { ReactNode } from "react"
import { Table } from "@/components/ui/table"
import "./data-table.css"

/**
 * A framed table. On a phone each row becomes a block, one line per cell: give every cell whose content does not
 * explain itself a `data-label`, shown in front of it there (the header row is hidden).
 */
export function DataTable({ children }: { children: ReactNode }) {
	return (
		<div className="overflow-hidden rounded-xl border bg-card">
			<Table className="data-table">{children}</Table>
		</div>
	)
}
