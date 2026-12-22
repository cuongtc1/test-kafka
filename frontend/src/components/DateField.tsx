import { CalendarDays } from "lucide-react"
import { useState } from "react"
import { Field } from "@/components/FormField"
import { Calendar } from "@/components/ui/calendar"
import { Popover, PopoverContent, PopoverTrigger } from "@/components/ui/popover"
import { formatDate, toIsoDate, toLocalDate } from "@/lib/format"
import { cn } from "@/lib/utils"
import { fieldAria } from "./fieldAria"

/**
 * Opens on a day (the chosen one, else today), ready for the arrow keys, not on the "previous month" button.
 * The autoFocus of the calendar comes too early inside a dialog: the dialog still holds the focus and takes it back.
 */
function focusDay(event: Event) {
	event.preventDefault()
	const content = event.currentTarget as HTMLElement
	content.querySelector<HTMLElement>("[role=grid] button[tabindex='0']")?.focus()
}

/** A labelled date, chosen in a calendar in the colors of the app. Dates are ISO strings ("2027-01-11"), or "". */
export function DateField({
	id,
	label,
	value,
	onChange,
	min,
	error,
}: {
	id: string
	label: string
	value: string
	onChange: (value: string) => void
	/** The first date that can be chosen. */
	min?: string
	error?: string
}) {
	const [open, setOpen] = useState(false)
	const selected = value ? toLocalDate(value) : undefined
	return (
		<Field id={id} label={label} error={error}>
			<Popover open={open} onOpenChange={setOpen}>
				<PopoverTrigger
					id={id}
					// The label names the button, which would hide its text (the date) from screen readers
					aria-label={`${label}: ${value ? formatDate(value) : "no date chosen"}`}
					className={cn(
						"flex h-10 w-full items-center justify-between rounded-lg border border-input px-3 text-sm transition-colors outline-none focus-visible:border-ring focus-visible:ring-3 focus-visible:ring-ring/50 aria-expanded:border-ring aria-invalid:border-destructive",
						!value && "text-muted-foreground",
					)}
					{...fieldAria(id, error)}
				>
					{value ? formatDate(value) : "Choose a date"}
					<CalendarDays className="size-4 text-muted-foreground" />
				</PopoverTrigger>
				<PopoverContent align="start" className="w-auto rounded-2xl p-3 shadow-lg" onOpenAutoFocus={focusDay}>
					<Calendar
						mode="single"
						required
						weekStartsOn={1}
						selected={selected}
						defaultMonth={selected ?? (min ? toLocalDate(min) : undefined)}
						disabled={min ? { before: toLocalDate(min) } : undefined}
						onSelect={(date) => {
							onChange(toIsoDate(date))
							setOpen(false)
						}}
						className="p-0 [--cell-radius:9999px] [--cell-size:--spacing(9)]"
						classNames={{
							caption_label: "font-heading text-base font-bold",
							today: "rounded-full bg-highlight font-bold text-highlight-foreground",
						}}
					/>
				</PopoverContent>
			</Popover>
		</Field>
	)
}
