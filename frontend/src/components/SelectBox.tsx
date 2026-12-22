import type { ReactNode } from "react"
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from "@/components/ui/select"
import { cn } from "@/lib/utils"

/** Radix does not allow an item with an empty value, so the `null` choice ("All topics") travels as this one. */
const NONE = "none"

export type Choice<T> = { value: T; label: ReactNode }

/**
 * One choice out of a list. The list opens under the box instead of over it, and is at least as wide.
 *
 * @param value the chosen value; one that is not among the choices shows the placeholder
 */
export function SelectBox<T extends string | null>({
	value,
	choices,
	onChange,
	placeholder,
	className,
	...trigger
}: {
	value: T
	choices: readonly Choice<T>[]
	onChange: (value: T) => void
	placeholder?: string
	className?: string
	id?: string
	"aria-label"?: string
	"aria-invalid"?: boolean
	"aria-describedby"?: string
}) {
	const chosen = choices.some((choice) => choice.value === value)
	return (
		<Select
			value={chosen ? (value ?? NONE) : ""}
			onValueChange={(next) => {
				const choice = choices.find((candidate) => (candidate.value ?? NONE) === next)
				if (choice) {
					onChange(choice.value)
				}
			}}
		>
			<SelectTrigger className={cn("bg-card pr-3 pl-3.5 data-[size=default]:h-10", className)} {...trigger}>
				<SelectValue placeholder={placeholder} />
			</SelectTrigger>
			<SelectContent position="popper" sideOffset={4} className="rounded-xl p-1.5 shadow-lg">
				{choices.map((choice) => (
					<SelectItem
						key={choice.value ?? NONE}
						value={choice.value ?? NONE}
						className="rounded-lg py-2 pr-10 pl-3 data-[state=checked]:font-semibold"
					>
						{choice.label}
					</SelectItem>
				))}
			</SelectContent>
		</Select>
	)
}
