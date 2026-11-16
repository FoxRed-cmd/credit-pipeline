import { Icon } from "./Icon";

interface PaginationProps {
  page: number;
  pageSize: number;
  totalPages: number;
  totalElements: number;
  /** Сколько строк реально пришло на странице: последняя может быть неполной. */
  visibleCount: number;
  onPageChange: (page: number) => void;
}

/** Пагинация дизайн-системы: сводка «показано … из …» и кнопки страниц. */
export function Pagination({
  page,
  pageSize,
  totalPages,
  totalElements,
  visibleCount,
  onPageChange,
}: PaginationProps) {
  const start = page * pageSize;
  const pages = Math.max(totalPages, 1);
  return (
    <div className="pagination">
      <span>
        {totalElements === 0
          ? "Показано 0"
          : `Показано ${start + 1}–${Math.min(start + visibleCount, totalElements)} из ${totalElements}`}
      </span>
      <div className="pagination__pages">
        <button
          type="button"
          className="page-btn"
          aria-label="Предыдущая страница"
          disabled={page === 0}
          onClick={() => onPageChange(Math.max(0, page - 1))}
        >
          <Icon name="chevron-left" size="sm" />
        </button>
        {Array.from({ length: pages }, (_, index) => (
          <button
            type="button"
            key={index}
            className="page-btn"
            aria-current={page === index ? "true" : undefined}
            onClick={() => onPageChange(index)}
          >
            {index + 1}
          </button>
        ))}
        <button
          type="button"
          className="page-btn"
          aria-label="Следующая страница"
          disabled={page + 1 >= pages}
          onClick={() => onPageChange(page + 1)}
        >
          <Icon name="chevron-right" size="sm" />
        </button>
      </div>
    </div>
  );
}
