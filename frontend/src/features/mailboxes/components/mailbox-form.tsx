'use client';

import { useEffect, useMemo, useRef, useState, type ReactNode } from 'react';
import { useForm, type Path } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { Loader2 } from 'lucide-react';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import {
  mailboxFormSchema,
  type MailboxFormValues,
} from '@/features/mailboxes/schemas/mailbox-form-schema';
import { describeMailboxSaveError } from '@/features/mailboxes/utils/describe-mailbox-save-error';
import {
  DEFAULT_PORTS,
  detectProvider,
  findProvider,
  MAIL_PROVIDERS,
  preferredFolderNames,
  type ProviderId,
} from '@/features/mailboxes/utils/providers';
import {
  type MailboxInput,
  type MailboxSaveError,
  type MailSecurity,
  type MailServerTarget,
} from '@/types/mailbox';
import {
  ChoiceGroup,
  controlClassName,
  Field,
  PasswordInput,
  Step,
} from './form-parts';
import ServerFields from './server-fields';

type MailboxFormProps = {
  /** signup: a numbered sequence, passwords required. edit: an empty password keeps the current one. */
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

const PROVIDER_CHOICES: {
  value: ProviderId;
  label: string;
  description: string;
}[] = [
  ...MAIL_PROVIDERS.map((p) => ({
    value: p.id,
    label: p.name,
    description: p.requirement,
  })),
  { value: 'other', label: 'Other', description: 'Any IMAP server' },
];

const SECURITY_LABELS: Record<MailSecurity, string> = {
  SSL_TLS: 'SSL/TLS',
  STARTTLS: 'STARTTLS',
};

/**
 * Server settings can stay collapsed when they are exactly a provider's and the
 * user name is the email address, so nothing hidden differs from the summary.
 */
function canCollapseServers(values: MailboxFormValues, provider: ProviderId) {
  return (
    provider !== 'other' &&
    values.smtpUsesImapCredentials &&
    values.imap.username === values.emailAddress
  );
}

/** Fields to highlight for an error returned by the backend. */
function fieldsForError(
  error: MailboxSaveError,
  values: MailboxFormValues,
  serversCollapsed: boolean,
): FieldName[] {
  if (error.kind !== 'connection') return [];
  const { target, reason, detail } = error;
  // With shared credentials, the SMTP user name and password are the IMAP ones
  const credentials =
    target === 'smtp' && values.smtpUsesImapCredentials ? 'imap' : target;
  switch (reason) {
    case 'auth':
      return [
        // While collapsed, the user name is the email address
        serversCollapsed ? 'emailAddress' : `${credentials}.username`,
        `${credentials}.password`,
      ];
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

const isInsideServerSettings = (field: FieldName) =>
  field.startsWith('smtp.') ||
  (field.startsWith('imap.') && field !== 'imap.password');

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

  // At signup the user picks the provider first; when editing it is detected
  const [providerId, setProviderId] = useState<ProviderId | null>(() =>
    mode === 'edit' ? detectProvider(defaultValues) : null,
  );
  const [serversOpen, setServersOpen] = useState(
    () =>
      mode === 'edit' &&
      !canCollapseServers(defaultValues, detectProvider(defaultValues)),
  );
  const provider = findProvider(providerId);
  const serversCollapsed = provider !== undefined && !serversOpen;
  const values = watch();

  // While collapsed, the user name follows the email address
  useEffect(() => {
    if (serversCollapsed) {
      setValue('imap.username', values.emailAddress.trim());
    }
  }, [serversCollapsed, values.emailAddress, setValue]);

  const serversCollapsedRef = useRef(serversCollapsed);
  serversCollapsedRef.current = serversCollapsed;
  useEffect(() => {
    if (!error) return;
    const fields = fieldsForError(
      error,
      getValues(),
      serversCollapsedRef.current,
    );
    if (fields.some(isInsideServerSettings)) {
      setServersOpen(true);
    }
    for (const field of fields) {
      setError(field, { type: 'server' });
    }
  }, [error, getValues, setError]);

  const chooseProvider = (id: ProviderId) => {
    const previous = provider;
    setProviderId(id);
    const selected = findProvider(id);
    const options = { shouldDirty: true };
    if (!selected) {
      // Moving away from a provider: its servers and folders would only mislead
      if (previous) {
        setValue('imap.host', '', options);
        setValue('smtp.host', '', options);
        setValue('trashFolder', '', options);
        setValue('sentFolder', '', options);
      }
      setServersOpen(true);
      return;
    }
    for (const target of ['imap', 'smtp'] as const) {
      setValue(`${target}.host`, selected[target].host, options);
      setValue(`${target}.port`, selected[target].port, options);
      setValue(`${target}.security`, selected[target].security, options);
    }
    setValue('smtpUsesImapCredentials', true, options);
    const folders = preferredFolderNames(selected);
    setValue('trashFolder', folders.trashFolder, options);
    setValue('sentFolder', folders.sentFolder, options);
    setServersOpen(false);
  };

  const chooseFolderNames = (id: string) => {
    const names = provider?.folderNames.find((n) => n.id === id);
    if (!names) return;
    setValue('trashFolder', names.folders.trashFolder, { shouldDirty: true });
    setValue('sentFolder', names.folders.sentFolder, { shouldDirty: true });
  };
  const currentFolderNames =
    provider?.folderNames.find(
      (n) =>
        n.folders.trashFolder === values.trashFolder &&
        n.folders.sentFolder === values.sentFolder,
    )?.id ?? null;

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

  // Most servers use the email address as the user name
  const fillEmptyUsernames = () => {
    const email = getValues('emailAddress').trim();
    for (const target of ['imap', 'smtp'] as const) {
      if (getValues(`${target}.username`).trim() === '') {
        setValue(`${target}.username`, email);
      }
    }
  };

  const step = (n: number) => (mode === 'signup' ? n : undefined);
  const passwordPlaceholder = mode === 'edit' ? 'Unchanged' : undefined;
  const message = alert ?? (error ? describeMailboxSaveError(error) : null);

  return (
    <form
      onSubmit={handleSubmit(onSubmit)}
      noValidate
      className="flex flex-col"
    >
      <fieldset disabled={isSubmitting} className="flex min-w-0 flex-col">
        <Step
          number={step(1)}
          title="Mail provider"
          description={
            mode === 'signup' ? 'Where your mailbox is hosted.' : undefined
          }
        >
          <ChoiceGroup
            name="mail-provider"
            label="Mail provider"
            choices={PROVIDER_CHOICES}
            value={providerId}
            onChange={chooseProvider}
            columns={3}
          />
        </Step>

        {providerId && (
          <>
            <Step number={step(2)} title="Your account">
              <Field
                id="mailbox-display-name"
                label="Your name"
                hint="Shown to the people you write to."
                error={errors.displayName?.message}
              >
                <Input
                  id="mailbox-display-name"
                  className={controlClassName}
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
                  className={controlClassName}
                  type="email"
                  inputMode="email"
                  autoCapitalize="none"
                  autoComplete="email"
                  placeholder={
                    provider?.id === 'gmail' ? 'you@gmail.com' : undefined
                  }
                  aria-invalid={!!errors.emailAddress}
                  {...register('emailAddress', { onBlur: fillEmptyUsernames })}
                />
              </Field>
              <Field
                id="mailbox-imap-password"
                label="Password"
                hint={
                  <>
                    {mode === 'edit' &&
                      'Leave blank to keep the current password. '}
                    {!values.smtpUsesImapCredentials &&
                      'For incoming mail. The outgoing mail password is under Mail servers. '}
                    {provider && (
                      <>
                        {provider.password.hint}{' '}
                        <a
                          href={provider.password.helpUrl}
                          target="_blank"
                          rel="noreferrer"
                          className="font-medium text-foreground underline underline-offset-2"
                        >
                          {provider.password.helpLabel}
                        </a>
                      </>
                    )}
                  </>
                }
                error={errors.imap?.password?.message}
              >
                <PasswordInput
                  id="mailbox-imap-password"
                  autoComplete="new-password"
                  placeholder={passwordPlaceholder}
                  aria-invalid={!!errors.imap?.password}
                  {...register('imap.password')}
                />
              </Field>
            </Step>

            <Step
              number={step(3)}
              title="Mail servers"
              description={
                serversCollapsed
                  ? `The standard settings for ${provider?.name}.`
                  : 'Your provider’s help pages list these as IMAP and SMTP settings.'
              }
            >
              {serversCollapsed ? (
                <div className="flex flex-col gap-3">
                  <dl className="grid grid-cols-[auto_1fr] gap-x-4 gap-y-1.5 text-sm">
                    {(['imap', 'smtp'] as const).map((target) => (
                      <div key={target} className="contents">
                        <dt className="text-muted-foreground">
                          {target === 'imap' ? 'Incoming' : 'Outgoing'}
                        </dt>
                        <dd className="min-w-0 break-words">
                          {values[target].host}, port {values[target].port},{' '}
                          {SECURITY_LABELS[values[target].security]}
                        </dd>
                      </div>
                    ))}
                  </dl>
                  <Button
                    type="button"
                    variant="outline"
                    className="h-10 self-start"
                    onClick={() => setServersOpen(true)}
                  >
                    Change server settings
                  </Button>
                </div>
              ) : (
                <div className="flex flex-col gap-7">
                  <ServerFields
                    target="imap"
                    title="Incoming mail (IMAP)"
                    register={register}
                    errors={errors}
                    credentials="username"
                    onSecurityChange={syncPort}
                  />
                  <ServerFields
                    target="smtp"
                    title="Outgoing mail (SMTP)"
                    register={register}
                    errors={errors}
                    credentials={
                      values.smtpUsesImapCredentials
                        ? 'none'
                        : 'username-and-password'
                    }
                    passwordPlaceholder={passwordPlaceholder}
                    onSecurityChange={syncPort}
                  >
                    <label className="flex items-center gap-2 text-sm">
                      <input
                        type="checkbox"
                        className="size-4 accent-[#0d1630]"
                        {...register('smtpUsesImapCredentials')}
                      />
                      Same user name and password as incoming mail
                    </label>
                  </ServerFields>
                </div>
              )}
            </Step>

            <Step
              number={step(4)}
              title="Folders"
              description="Where deleted mail is moved and sent mail is saved, as named on your mail server."
            >
              {provider && provider.folderNames.length > 1 && (
                <div className="flex flex-col gap-1.5">
                  <p className="text-sm font-medium">
                    {provider.name} display language
                  </p>
                  <ChoiceGroup
                    name="folder-names"
                    label={`${provider.name} display language`}
                    choices={provider.folderNames.map((n) => ({
                      value: n.id,
                      label: n.label,
                    }))}
                    value={currentFolderNames}
                    onChange={chooseFolderNames}
                    columns={2}
                  />
                </div>
              )}
              <Field
                id="mailbox-trash-folder"
                label="Trash folder"
                error={errors.trashFolder?.message}
              >
                <Input
                  id="mailbox-trash-folder"
                  className={controlClassName}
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
                  className={controlClassName}
                  autoCapitalize="none"
                  autoCorrect="off"
                  aria-invalid={!!errors.sentFolder}
                  {...register('sentFolder')}
                />
              </Field>
            </Step>
          </>
        )}
      </fieldset>

      {providerId && (
        <div className="flex flex-col gap-3 border-t pt-7">
          {message && (
            <div
              role="alert"
              className="rounded-lg border border-destructive/40 bg-destructive/10 p-3 text-sm text-destructive"
            >
              {message}
            </div>
          )}
          <Button
            type="submit"
            className="h-11 text-base"
            disabled={isSubmitting}
          >
            {isSubmitting ? (
              <>
                <Loader2 className="animate-spin" />
                Checking the connection…
              </>
            ) : (
              submitLabel
            )}
          </Button>
          <p
            aria-live="polite"
            className="text-center text-xs text-muted-foreground"
          >
            {isSubmitting
              ? 'Signing in to your incoming and outgoing mail servers. This can take up to a minute.'
              : 'Nothing is saved until both servers accept the connection.'}
          </p>
        </div>
      )}
    </form>
  );
}
