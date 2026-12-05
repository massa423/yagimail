import { Card } from '@/components/ui/card';
import { Separator } from '@/components/ui/separator';
import { Skeleton } from '@/components/ui/skeleton';

const ROW_COUNT = 6;

export default function FolderListSkeleton() {
  return (
    <div className="p-3" role="status" aria-busy="true">
      <span className="sr-only">Loading folders…</span>
      <Card className="gap-0 py-0">
        {Array.from({ length: ROW_COUNT }).map((_, i) => (
          <div key={i}>
            <div className="flex items-center p-4 space-x-3">
              <Skeleton className="w-10 h-10 rounded-full flex-shrink-0" />
              <div className="flex-1 space-y-2">
                <Skeleton className="h-4 w-1/3" />
                <Skeleton className="h-3 w-2/3" />
              </div>
              <Skeleton className="h-3 w-12" />
            </div>
            {i < ROW_COUNT - 1 && <Separator className="ml-[68px]" />}
          </div>
        ))}
      </Card>
    </div>
  );
}
