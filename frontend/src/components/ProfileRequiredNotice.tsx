import { Alert } from "react-bootstrap";
import { Link } from "react-router-dom";

export function ProfileRequiredNotice() {
  return (
    <Alert variant="warning" className="profile-required">
      <Alert.Heading>Сначала заполните профиль</Alert.Heading>
      <p className="mb-3">
        Без профиля клиента нельзя создать заявку: паспортные данные и телефон нужны для проверки
        документов и подтверждения личности перед подписанием.
      </p>
      <Link className="btn btn-warning" to="/profile">
        Заполнить профиль
      </Link>
    </Alert>
  );
}
