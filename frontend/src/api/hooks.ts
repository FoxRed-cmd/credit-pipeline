import { useQuery } from "@tanstack/react-query";
import { fetchMe } from "./client";

export function useMe() {
  return useQuery({
    queryKey: ["me"],
    queryFn: fetchMe,
    staleTime: 60_000,
  });
}
