import {
  ApolloClient,
  InMemoryCache,
  HttpLink,
  split,
  from,
} from "@apollo/client";
import { setContext } from "@apollo/client/link/context";
import { GraphQLWsLink } from "@apollo/client/link/subscriptions";
import { createClient } from "graphql-ws";
import { getMainDefinition } from "@apollo/client/utilities";

const GRAPHQL_URL =
  process.env.NEXT_PUBLIC_GRAPHQL_URL ?? "http://localhost:8080/graphql";

const WS_URL =
  process.env.NEXT_PUBLIC_WS_URL ?? "ws://localhost:8080/graphql";

// --------------- Auth Link ---------------

const authLink = setContext((_, { headers }) => {
  if (typeof window === "undefined") {
    return { headers };
  }
  const token = localStorage.getItem("token");
  return {
    headers: {
      ...headers,
      Authorization: token ? `Bearer ${token}` : "",
    },
  };
});

// --------------- HTTP Link ---------------

const httpLink = new HttpLink({
  uri: GRAPHQL_URL,
});

// --------------- WebSocket Link (subscriptions) ---------------

const wsLink =
  typeof window !== "undefined"
    ? new GraphQLWsLink(
        createClient({
          url: () => {
            const token = localStorage.getItem("token");
            const base = WS_URL;
            return token ? `${base}?token=${encodeURIComponent(token)}` : base;
          },
          connectionParams: () => {
            const token = localStorage.getItem("token");
            return {
              Authorization: token ? `Bearer ${token}` : "",
            };
          },
        })
      )
    : null;

// --------------- Split Link (route queries/mutations to HTTP, subscriptions to WS) ---------------

const splitLink =
  typeof window !== "undefined" && wsLink
    ? split(
        ({ query }) => {
          const definition = getMainDefinition(query);
          return (
            definition.kind === "OperationDefinition" &&
            definition.operation === "subscription"
          );
        },
        wsLink,
        from([authLink, httpLink])
      )
    : from([authLink, httpLink]);

// --------------- Cache ---------------

const cache = new InMemoryCache({
  typePolicies: {
    Query: {
      fields: {
        novels: {
          keyArgs: false,
          merge(existing, incoming) {
            if (!existing) return incoming;
            return {
              ...incoming,
              edges: [...existing.edges, ...incoming.edges],
            };
          },
        },
        eventLog: {
          keyArgs: ["aggregateId"],
          merge(existing, incoming) {
            if (!existing) return incoming;
            return {
              ...incoming,
              edges: [...existing.edges, ...incoming.edges],
            };
          },
        },
      },
    },
  },
});

// --------------- Apollo Client ---------------

const client = new ApolloClient({
  link: splitLink,
  cache,
});

export default client;
