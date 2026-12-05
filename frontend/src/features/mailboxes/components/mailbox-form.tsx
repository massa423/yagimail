'use client';

import { useEffect, useMemo, useState, type ReactNode } from 'react';
import {
  useForm,
  type FieldErrors,
  type Path,
  type UseFormRegister,
} from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { Loader2 } from 'lucide-react';
import { Button } from '@/components/ui/button';
import {
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
} from '@/components/ui/card';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import {
  mailboxFormSchema,
  type MailboxFormValues,
} from '@/features/mailboxes/schemas/mailbox-form-schema';
import { describeMailboxSaveError } from '@/features/mailboxes/utils/describe-mailbox-save-error';
import {
  DEFAULT_PORTS,
  MAILBOX_PRESETS,
} from '@/features/mailboxes/utils/presets';
import {
  type MailboxInput,
  type MailboxSaveError,
  type MailSecurity,
  type MailServerTarget,
} from '@/types/mailbox';

type MailboxFormProps = {
  /** signup: passwords are required. edit: an empty password keeps the current one. */
  mode: 'signup' | 'edit';
  defaultValues: MailboxFormValues;
  submitLabel: string;
  isSubmitting: boolean;
  /** Error from the last save. The related fields are highlighted. */
  error: MailboxSaveError | null;
  /** Shown instead of the error message, for problems outside the form. */
  alert?: ReactNode;
  onSubmit: (input: MailboxInput) => void;
};

type FieldName = Path<MailboxFormValues>;

const selectClassName =
  'h-8 w-full min-w-0 rounded-lg border border-input bg-transparent px-2 text-base outline-none focus-visible:border-ring focus-visible:ring-3 focus-visible:ring-ring/50 aria-invalid:border-destructive md:text-sm dark:bg-input/30';

/** Fields to highlight for an error returned by the backend. */
function fieldsForError(
  error: MailboxSaveError,
  values: MailboxFormValues,
): FieldName[] {
  if (error.kind !== 'connection') return [];
  const { target, reason, detail } = error;
  // With shared credentials, the SMTP user name and password are the IMAP fields
  const credentials =
    target === 'smtp' && values.smtpUsesImapCredentials ? 'imap' : target;
  switch (reason) {
    case 'auth':
      return [`${credentials}.username`, `${credentials}.password`];
    case 'connect':
      return [`${target}.host`, `${target}.port`];
    case 'tls':
      return [`${target}.security`, `${target}.port`];
    case 'host_not_allowed':
      return [`${target}.host`];
    case 'folder_not_found': {
      const folders = (['trashFolder', 'sentFolder'] as const).filter(
        (name) => values[name].trim() === detail,
      );
      return folders.length > 0 ? folders : ['trashFolder', 'sentFolder'];
    }
  }
}

export default function MailboxForm({
  mode,
  defaultValues,
  submitLabel,
  isSubmitting,
  error,
  alert,
  onSubmit,
}: MailboxFormProps) {
  const schema = useMemo(
    () => mailboxFormSchema({ requirePasswords: mode === 'signup' }),
    [mode],
  );
  const {
    register,
    handleSubmit,
    watch,
    getValues,
    setValue,
    setError,
    formState: { errors },
  } = useForm<MailboxFormValues, unknown, MailboxInput>({
    resolver: zodResolver(schema),
    defaultValues,
  });
  const [presetId, setPresetId] = useState('');
  const preset = MAILBOX_PRESETS.find((p) => p.id === presetId);
  const smtpUsesImapCredentials = watch('smtpUsesImapCredentials');

  useEffect(() => {
    if (!error) return;
    for (const field of fieldsForError(error, getValues())) {
      setError(field, { type: 'server' });
    }
  }, [error, getValues, setError]);

  const applyPreset = (id: string) => {
    setPresetId(id);
    const selected = MAILBOX_PRESETS.find((p) => p.id === id);
    if (!selected) return;
    const options = { shouldDirty: true };
    for (const target of ['imap', 'smtp'] as const) {
      setValue(`${target}.host`, selected[target].host, options);
      setValue(`${target}.port`, selected[target].port, options);
      setValue(`${target}.security`, selected[target].security, options);
    }
    setValue('trashFolder', selected.trashFolder, options);
    setValue('sentFolder', selected.sentFolder, options);
  };

  // Switch to the standard port when the security changes, unless the port was customized
  const syncPort = (target: MailServerTarget, security: MailSecurity) => {
    const port = getValues(`${target}.port`);
    const other: MailSecurity = security === 'SSL_TLS' ? 'STARTTLS' : 'SSL_TLS';
    if (Number.isNaN(port) || port === DEFAULT_PORTS[target][other]) {
      setValue(`${target}.port`, DEFAULT_PORTS[target][security], {
        shouldValidate: true,
      });
    }
  };

  // Most providers use the email address as the user name
  const fillEmptyUsernames = () => {
    const email = getValues('emailAddress').trim();
    for (const target of ['imap', 'smtp'] as const) {
      if (getValues(`${target}.username`).trim() === '') {
        setValue(`${target}.username`, email);
      }
    }
  };

  const passwordPlaceholder =
    mode === 'edit' ? 'Leave blank to keep the current password' : undefined;
  const message = alert ?? (error ? describeMailboxSaveError(error) : null);

  return (
    <form
      onSubmit={handleSubmit(onSubmit)}
      noValidate
      className="flex flex-col gap-3 p-3"
    >
      <Section
        title="Mail provider"
        description="Fills in the server settings for a common provider."
      >
        <Field id="mailbox-preset" label="Provider">
          <select
            id="mailbox-preset"
            className={selectClassName}
            value={presetId}
            onChange={(e) => applyPreset(e.target.value)}
          >
            <option value="">Other (enter manually)</option>
            {MAILBOX_PRESETS.map((p) => (
              <option key={p.id} value={p.id}>
                {p.label}
              </option>
            ))}
          </select>
        </Field>
        {preset && <p className="text-muted-foreground">{preset.note}</p>}
      </Section>

      <Section title="Account">
        <Field
          id="mailbox-display-name"
          label="Your name"
          hint="Shown to recipients as the sender name."
          error={errors.displayName?.message}
        >
          <Input
            id="mailbox-display-name"
            autoComplete="name"
            aria-invalid={!!errors.displayName}
            {...register('displayName')}
          />
        </Field>
        <Field
          id="mailbox-email"
          label="Email address"
          error={errors.emailAddress?.message}
        >
          <Input
            id="mailbox-email"
            type="email"
            inputMode="email"
            autoCapitalize="none"
            autoComplete="email"
            aria-invalid={!!errors.emailAddress}
            {...register('emailAddress', { onBlur: fillEmptyUsernames })}
          />
        </Field>
      </Section>

      <ServerSection
        target="imap"
        title="Incoming mail (IMAP)"
        register={register}
        errors={errors}
        showCredentials
        passwordPlaceholder={passwordPlaceholder}
        onSecurityChange={syncPort}
      />

      <ServerSection
        target="smtp"
        title="Outgoing mail (SMTP)"
        register={register}
        errors={errors}
        showCredentials={!smtpUsesImapCredentials}
        passwordPlaceholder={passwordPlaceholder}
        onSecurityChange={syncPort}
      >
        <label className="flex items-center gap-2">
          <input
            type="checkbox"
            className="h-4 w-4 accent-primary"
            {...register('smtpUsesImapCredentials')}
          />
          Use the same user name and password as IMAP
        </label>
      </ServerSection>

      <Section
        title="Folders"
        description="Folder names on the IMAP server. Deleted mails are moved to the trash folder, and sent mails are saved to the sent folder."
      >
        <Field
          id="mailbox-trash-folder"
          label="Trash folder"
          error={errors.trashFolder?.message}
        >
          <Input
            id="mailbox-trash-folder"
            autoCapitalize="none"
            autoCorrect="off"
            aria-invalid={!!errors.trashFolder}
            {...register('trashFolder')}
          />
        </Field>
        <Field
          id="mailbox-sent-folder"
          label="Sent folder"
          error={errors.sentFolder?.message}
        >
          <Input
            id="mailbox-sent-folder"
            autoCapitalize="none"
            autoCorrect="off"
            aria-invalid={!!errors.sentFolder}
            {...register('sentFolder')}
          />
        </Field>
      </Section>

      {message && (
        <div
          role="alert"
          className="rounded-lg border border-destructive/40 bg-destructive/10 p-3 text-sm text-destructive"
        >
          {message}
        </div>
      )}

      <Button type="submit" size="lg" disabled={isSubmitting}>
        {isSubmitting ? (
          <>
            <Loader2 className="animate-spin" />
            Checking the connection…
          </>
        ) : (
          submitLabel
        )}
      </Button>
    </form>
  );
}

type ServerSectionProps = {
  target: MailServerTarget;
  title: string;
  register: UseFormRegister<MailboxFormValues>;
  errors: FieldErrors<MailboxFormValues>;
  showCredentials: boolean;
  passwordPlaceholder?: string;
  onSecurityChange: (target: MailServerTarget, security: MailSecurity) => void;
  children?: ReactNode;
};

function ServerSection({
  target,
  title,
  register,
  errors,
  showCredentials,
  passwordPlaceholder,
  onSecurityChange,
  children,
}: ServerSectionProps) {
  const fieldErrors = errors[target];
  const id = (name: string) => `mailbox-${target}-${name}`;

  return (
    <Section title={title}>
      <Field id={id('host')} label="Server" error={fieldErrors?.host?.message}>
        <Input
          id={id('host')}
          inputMode="url"
          autoCapitalize="none"
          autoCorrect="off"
          placeholder={`${target}.example.com`}
          aria-invalid={!!fieldErrors?.host}
          {...register(`${target}.host`)}
        />
      </Field>
      <div className="grid grid-cols-2 gap-3">
        <Field
          id={id('security')}
          label="Security"
          error={fieldErrors?.security?.message}
        >
          <select
            id={id('security')}
            className={selectClassName}
            aria-invalid={!!fieldErrors?.security}
            {...register(`${target}.security`, {
              onChange: (e) =>
                onSecurityChange(target, e.target.value as MailSecurity),
            })}
          >
            <option value="SSL_TLS">SSL/TLS</option>
            <option value="STARTTLS">STARTTLS</option>
          </select>
        </Field>
        <Field id={id('port')} label="Port" error={fieldErrors?.port?.message}>
          <Input
            id={id('port')}
            type="number"
            inputMode="numeric"
            aria-invalid={!!fieldErrors?.port}
            {...register(`${target}.port`, { valueAsNumber: true })}
          />
        </Field>
      </div>
      {children}
      {showCredentials && (
        <>
          <Field
            id={id('username')}
            label="User name"
            error={fieldErrors?.username?.message}
          >
            <Input
              id={id('username')}
              autoCapitalize="none"
              autoCorrect="off"
              autoComplete="off"
              aria-invalid={!!fieldErrors?.username}
              {...register(`${target}.username`)}
            />
          </Field>
          <Field
            id={id('password')}
            label="Password"
            error={fieldErrors?.password?.message}
          >
            <Input
              id={id('password')}
              type="password"
              autoComplete="new-password"
              placeholder={passwordPlaceholder}
              aria-invalid={!!fieldErrors?.password}
              {...register(`${target}.password`)}
            />
          </Field>
        </>
      )}
    </Section>
  );
}

function Section({
  title,
  description,
  children,
}: {
  title: string;
  description?: string;
  children: ReactNode;
}) {
  return (
    <Card>
      <CardHeader>
        <CardTitle>{title}</CardTitle>
        {description && <CardDescription>{description}</CardDescription>}
      </CardHeader>
      <CardContent className="flex flex-col gap-3">{children}</CardContent>
    </Card>
  );
}

function Field({
  id,
  label,
  hint,
  error,
  children,
}: {
  id: string;
  label: string;
  hint?: string;
  error?: string;
  children: ReactNode;
}) {
  return (
    <div className="flex flex-col gap-1.5">
      <Label htmlFor={id}>{label}</Label>
      {children}
      {hint && <p className="text-xs text-muted-foreground">{hint}</p>}
      {error && <p className="text-sm text-destructive">{error}</p>}
    </div>
  );
}
