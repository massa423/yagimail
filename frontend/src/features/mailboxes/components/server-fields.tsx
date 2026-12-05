'use client';

import { type ReactNode } from 'react';
import { type FieldErrors, type UseFormRegister } from 'react-hook-form';
import { Input } from '@/components/ui/input';
import { type MailboxFormValues } from '@/features/mailboxes/schemas/mailbox-form-schema';
import { type MailSecurity, type MailServerTarget } from '@/types/mailbox';
import {
  controlClassName,
  Field,
  PasswordInput,
  selectClassName,
} from './form-parts';

type ServerFieldsProps = {
  target: MailServerTarget;
  title: string;
  register: UseFormRegister<MailboxFormValues>;
  errors: FieldErrors<MailboxFormValues>;
  /** The IMAP password is entered under "Your account", so IMAP shows only the user name */
  credentials: 'username' | 'username-and-password' | 'none';
  passwordPlaceholder?: string;
  onSecurityChange: (target: MailServerTarget, security: MailSecurity) => void;
  children?: ReactNode;
};

export default function ServerFields({
  target,
  title,
  register,
  errors,
  credentials,
  passwordPlaceholder,
  onSecurityChange,
  children,
}: ServerFieldsProps) {
  const fieldErrors = errors[target];
  const id = (name: string) => `mailbox-${target}-${name}`;

  return (
    <div className="flex flex-col gap-4">
      <h3 className="text-sm font-semibold">{title}</h3>
      <Field id={id('host')} label="Server" error={fieldErrors?.host?.message}>
        <Input
          id={id('host')}
          className={controlClassName}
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
            className={controlClassName}
            type="number"
            inputMode="numeric"
            aria-invalid={!!fieldErrors?.port}
            {...register(`${target}.port`, { valueAsNumber: true })}
          />
        </Field>
      </div>
      {children}
      {credentials !== 'none' && (
        <Field
          id={id('username')}
          label="User name"
          error={fieldErrors?.username?.message}
        >
          <Input
            id={id('username')}
            className={controlClassName}
            autoCapitalize="none"
            autoCorrect="off"
            autoComplete="off"
            aria-invalid={!!fieldErrors?.username}
            {...register(`${target}.username`)}
          />
        </Field>
      )}
      {credentials === 'username-and-password' && (
        <Field
          id={id('password')}
          label="Password"
          error={fieldErrors?.password?.message}
        >
          <PasswordInput
            id={id('password')}
            autoComplete="new-password"
            placeholder={passwordPlaceholder}
            aria-invalid={!!fieldErrors?.password}
            {...register(`${target}.password`)}
          />
        </Field>
      )}
    </div>
  );
}
