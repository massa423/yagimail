import { Separator } from '@/components/ui/separator';
import { Skeleton } from '@/components/ui/skeleton';

export default function MailDetailSkeleton() {
  return (
    <div role="status" aria-busy="true">
      <span className="sr-only">Loading email…</span>

      <div className="p-4 space-y-4">
        {/* Sender info */}
        <div className="flex items-center space-x-3">
          <Skeleton className="w-10 h-10 rounded-full flex-shrink-0" />
          <div className="flex-1 space-y-2">
            <Skeleton className="h-4 w-1/3" />
            <Skeleton className="h-3 w-1/2" />
          </div>
          <Skeleton className="h-3 w-16" />
        </div>

        {/* Subject */}
        <Skeleton className="h-6 w-3/4" />
      </div>

      <Separator />

      {/* Body */}
      <div className="p-4 space-y-2">
        <Skeleton className="h-3 w-full" />
        <Skeleton className="h-3 w-full" />
        <Skeleton className="h-3 w-5/6" />
        <Skeleton className="h-3 w-full" />
        <Skeleton className="h-3 w-2/3" />
      </div>
    </div>
  );
}
