import { useQuery } from "@tanstack/react-query";
import { fetchApplication, fetchMe, listApplications, listNotifications } from "./client";

export function useMe() {
  return useQuery({
    queryKey: ["me"],
    queryFn: fetchMe,
    staleTime: 60_000,
  });
}

export function useApplications() {
  return useQuery({
    queryKey: ["applications"],
    // В курсовом демо заявок единицы; берём максимум страницы, чтобы старые не терялись.
    queryFn: () => listApplications({ size: 100 }),
  });
}

export function useApplication(id: number) {
  return useQuery({
    queryKey: ["application", id],
    queryFn: () => fetchApplication(id),
    enabled: Number.isFinite(id),
  });
}

export function useNotifications() {
  return useQuery({
    queryKey: ["notifications"],
    queryFn: () => listNotifications(0, 100),
    staleTime: 30_000,
  });
}
