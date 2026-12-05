'use client';

import { useState, type ComponentProps, type ReactNode } from 'react';
import { Eye, EyeOff } from 'lucide-react';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { unbounded } from '@/lib/fonts';
import { cn } from '@/lib/utils';

// Taller than the default h-8 controls: this form is filled in on a phone
export const controlClassName = 'h-10';

export const selectClassName =
  'h-10 w-full min-w-0 rounded-lg border border-input bg-transparent px-2.5 text-base outline-none transition-colors focus-visible:border-ring focus-visible:ring-3 focus-visible:ring-ring/50 aria-invalid:border-destructive aria-invalid:ring-3 aria-invalid:ring-destructive/20 disabled:opacity-50 md:text-sm';

/** One part of the form. Numbered when the form is a sequence (signup). */
export function Step({
  number,
  title,
  description,
  children,
}: {
  number?: number;
  title: string;
  description?: string;
  children: ReactNode;
}) {
  return (
    <section className="flex flex-col gap-4 border-t py-7 first:border-t-0 first:pt-0">
      <div className="flex flex-col gap-1">
        <h2 className="flex items-baseline gap-3 text-base font-semibold">
          {number !== undefined && (
            <span
              aria-hidden
              className={cn(
                unbounded.className,
                'text-sm font-medium text-[#0d1630]/40',
              )}
            >
              {number}
            </span>
          )}
          {title}
        </h2>
        {description && (
          <p className="text-sm text-muted-foreground">{description}</p>
        )}
      </div>
      {children}
    </section>
  );
}

export function Field({
  id,
  label,
  hint,
  error,
  children,
}: {
  id: string;
  label: string;
  hint?: ReactNode;
  error?: string;
  children: ReactNode;
}) {
  return (
    <div className="flex min-w-0 flex-col gap-1.5">
      <Label htmlFor={id}>{label}</Label>
      {children}
      {hint && <p className="text-xs text-muted-foreground">{hint}</p>}
      {error && <p className="text-sm text-destructive">{error}</p>}
    </div>
  );
}

export function PasswordInput({
  className,
  ...props
}: ComponentProps<'input'>) {
  const [visible, setVisible] = useState(false);

  return (
    <div className="relative">
      <Input
        {...props}
        type={visible ? 'text' : 'password'}
        autoCapitalize="none"
        autoCorrect="off"
        spellCheck={false}
        className={cn(controlClassName, 'pr-10', className)}
      />
      <button
        type="button"
        onClick={() => setVisible((v) => !v)}
        aria-label={visible ? 'Hide password' : 'Show password'}
        aria-pressed={visible}
        className="absolute inset-y-0 right-0 flex w-10 items-center justify-center rounded-r-lg text-muted-foreground outline-none hover:text-foreground focus-visible:ring-3 focus-visible:ring-ring/50 disabled:pointer-events-none"
      >
        {visible ? <EyeOff className="size-4" /> : <Eye className="size-4" />}
      </button>
    </div>
  );
}

type Choice<T extends string> = {
  value: T;
  label: string;
  description?: string;
};

/** Radio buttons drawn as tiles. Used for the provider and Gmail's language. */
export function ChoiceGroup<T extends string>({
  name,
  label,
  choices,
  value,
  onChange,
  columns,
}: {
  name: string;
  label: string;
  choices: Choice<T>[];
  value: T | null;
  onChange: (value: T) => void;
  columns: 2 | 3;
}) {
  return (
    <div
      role="radiogroup"
      aria-label={label}
      className={cn(
        'grid gap-2',
        columns === 3 ? 'grid-cols-3' : 'grid-cols-2',
      )}
    >
      {choices.map((choice) => (
        <label
          key={choice.value}
          className="flex cursor-pointer flex-col gap-1 rounded-xl border p-3 transition-colors has-checked:border-[#0d1630] has-checked:bg-[#eef3ff] has-focus-visible:ring-3 has-focus-visible:ring-ring/50 has-disabled:cursor-default has-disabled:opacity-60"
        >
          <input
            type="radio"
            name={name}
            value={choice.value}
            checked={value === choice.value}
            onChange={() => onChange(choice.value)}
            className="sr-only"
          />
          <span className="text-sm font-semibold">{choice.label}</span>
          {choice.description && (
            <span className="text-xs text-muted-foreground">
              {choice.description}
            </span>
          )}
        </label>
      ))}
    </div>
  );
}
