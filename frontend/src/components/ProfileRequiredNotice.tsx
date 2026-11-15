import { Link } from "react-router-dom";
import { Notice } from "./Notice";

export function ProfileRequiredNotice() {
  return (
    <Notice variant="warn" title="Профиль не заполнен">
      <p>
        Без профиля клиента нельзя создать заявку: паспортные данные и телефон нужны для проверки
        документов и подтверждения личности перед подписанием.
      </p>
      <div style={{ marginTop: "var(--space-3)" }}>
        <Link className="btn btn--primary btn--sm" to="/profile">
          Заполнить профиль
        </Link>
      </div>
    </Notice>
  );
}
